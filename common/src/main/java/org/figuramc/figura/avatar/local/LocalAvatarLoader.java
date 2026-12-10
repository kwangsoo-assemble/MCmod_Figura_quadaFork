package org.figuramc.figura.avatar.local;


import net.minecraft.nbt.*;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Util;
import org.figuramc.figura.FiguraMod;
import org.figuramc.figura.avatar.AvatarManager;
import org.figuramc.figura.avatar.UserData;
import org.figuramc.figura.gui.FiguraToast;
import org.figuramc.figura.parsers.*;
import org.figuramc.figura.utils.FiguraIdentifier;
import org.figuramc.figura.utils.FiguraResourceListener;
import org.figuramc.figura.utils.FiguraText;
import org.figuramc.figura.utils.IOUtils;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import java.util.regex.Pattern;
import java.util.zip.GZIPOutputStream;

/**
 * class used to load avatars from a file
 * and used for hot-swapping
 */
public class LocalAvatarLoader {

    public static final boolean IS_WINDOWS = Util.getPlatform() == Util.OS.WINDOWS;
    private static final HashMap<Path, WatchKey> KEYS = new HashMap<>();

    private static CompletableFuture<Void> tasks;
    private static Path lastLoadedPath;
    private static LoadState loadState = LoadState.UNKNOWN;
    private static String loadError;

    private static WatchService watcher;

    // 몹 종류 → 이름 조건 → NBT — 같은 종류라도 이름 조건마다 아바타 하나 · 이름 조건 없는 아바타는 열쇠 ""(AvatarManager.getAvatarForEntity 가 고른다)
    public static final HashMap<Identifier, LinkedHashMap<String, CompoundTag>> CEM_AVATARS = new HashMap<>();
    // 이름 조건 — cem.json 의 "name" 을 /figura cem build 가 컴파일한 NBT 맨 위에 이 키로 담는다
    public static final String CEM_NAME_KEY = "cemName";
    public static final FiguraResourceListener AVATAR_LISTENER = FiguraResourceListener.createResourceListener("cem", manager -> {
        CEM_AVATARS.clear();
        AvatarManager.clearCEMAvatars();
        Set<String> exact = new HashSet<>();

        for (Map.Entry<Identifier, Resource> cem : manager.listResources("cem", location -> location.getNamespace().equals(FiguraMod.MOD_ID) && location.getPath().endsWith(".nbt")).entrySet()) {
            // id
            Identifier key = cem.getKey();
            String[] split = key.getPath().split("/");
            if (split.length <= 1)
                continue;

            String namespace = split[split.length - 2];
            String path = split[split.length - 1];
            // This is a 4 because .nbt has 4 characters
            // «<종류>.nbt» 또는 «<종류>.<이름 조각>.nbt» — 첫 점 앞이 몹 종류다(종류 이름에는 점이 없다)
            String base = path.substring(0, path.length() - 4);
            int dot = base.indexOf('.');
            boolean suffixed = dot >= 0;
            Identifier id = FiguraIdentifier.of(namespace, suffixed ? base.substring(0, dot) : base);

            // nbt
            CompoundTag nbt;
            try {
                nbt = NbtIo.readCompressed(cem.getValue().open(), NbtAccounter.unlimitedHeap());
            } catch (Exception e) {
                FiguraMod.LOGGER.error("Failed to load " + id + " avatar", e);
                continue;
            }

            // insert — 같은 종류 · 같은 이름이면 «<종류>.<이름 조각>.nbt» 가 이긴다(옛 jar 용으로 남겨 둔 «<종류>.nbt» 보다 새 빌드가 먼저)
            String name = cemName(nbt);
            String slot = id + "|" + name;
            if (!suffixed && exact.contains(slot)) {
                FiguraMod.LOGGER.info("Skipped CEM model " + key + " — a named file for " + id + " \"" + name + "\" wins");
                continue;
            }
            if (suffixed)
                exact.add(slot);
            FiguraMod.LOGGER.info("Loaded CEM model for " + id + (name.isEmpty() ? "" : " (name \"" + name + "\")"));
            CEM_AVATARS.computeIfAbsent(id, k -> new LinkedHashMap<>()).put(name, nbt);
        }
    });

    /** NBT 의 이름 조건 — 없으면 "" */
    public static String cemName(CompoundTag nbt) {
        return nbt.getStringOr(CEM_NAME_KEY, "");
    }

    /** 이름 조건을 파일 이름 조각으로 — 리소스 경로 글자(a-z 0-9 _ -)뿐이면 그대로 · 아니면 바꾸고 해시를 붙인다(점은 종류와의 경계라 못 쓴다) */
    public static String cemFileSuffix(String name) {
        String safe = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "_");
        return safe.equals(name) ? name : safe + "-" + Integer.toHexString(name.hashCode());
    }

    static {
        try {
            watcher = FileSystems.getDefault().newWatchService();
        } catch (Exception e) {
            FiguraMod.LOGGER.error("Failed to initialize the watcher service", e);
        }
    }

    // 공개(원래 protected): /figura cem build 가 이 큐에서 컴파일한다 — 스크립트 파서가 정적 상태를 가져 컴파일이 겹치면 안 된다
    public static void async(Runnable toRun) {
        if (tasks == null || tasks.isDone()) {
            tasks = CompletableFuture.runAsync(toRun);
        } else {
            tasks.thenRun(toRun);
        }
    }

    /**
     * Loads an NbtCompound from the specified path
     *
     * @param path - the file/folder for loading the avatar
     */
    public static void loadAvatar(Path path, UserData target) {
        // ★ 핫리로드 감시는 호스트 전용이다. tick() 이 lastLoadedPath 를 **로컬 플레이어에게** 다시 입히므로,
        //   남의 아바타(nonhost_load)를 컴파일하면서 감시를 옮기면 다음 파일 수정에 그 폴더가 호스트에게 떨어지고
        //   호스트 폴더의 감시는 끊긴다. target == null 은 clearAllAvatars 의 리셋 호출이라 호스트로 취급한다.
        boolean host = target == null || FiguraMod.isLocal(target.id);
        loadError = null;
        loadState = LoadState.UNKNOWN;
        if (host) resetWatchKeys();
        try {
            path = path == null ? null : path.getFileSystem() == FileSystems.getDefault() ? Path.of(path.toFile().getCanonicalPath()) : path.normalize();
        } catch (IOException e) {
        }
        if (host) lastLoadedPath = path;

        if (path == null || target == null)
            return;

        if (host) addWatchKey(path, KEYS::put);

        Path finalPath = path;
        async(() -> {
            try {
                FiguraMod.debug("--- avatar compiling: " + target.id + " ---");
                CompoundTag nbt = compileAvatarFolder(finalPath, target.id, true);

                // load
                target.loadAvatar(nbt);
            } catch (Throwable e) {
                loadError = e.getMessage();
                FiguraMod.LOGGER.error("Failed to load avatar from " + finalPath, e);
                FiguraToast.sendToast(FiguraText.of("toast.load_error"), FiguraText.of("gui.load_error." + LocalAvatarLoader.getLoadState()), FiguraToast.ToastType.ERROR);
            }
        });
    }

    /**
     * 아바타 폴더를 {@code Avatar.load} 가 읽는 NBT 로 컴파일한다 — {@link #loadAvatar} 가 안에서 만들던 것과 같다(거기서 떼어 냈다).
     * {@code /figura cem build} 도 이걸로 몹(CEM) 아바타를 만든다.
     *
     * @param owner      metadata 의 "uuid" 에 적힌다(읽는 곳은 없다). CEM 은 {@code Util.NIL_UUID}
     * @param trackState 단계를 {@link #getLoadState()} 에 알릴지 — 옷장 화면이 로컬 아바타 로드 단계로 보여 주므로 로컬 로드만 true
     */
    public static CompoundTag compileAvatarFolder(Path folder, UUID owner, boolean trackState) throws Exception {
        // 같은 폴더 한 번만 컴파일 (2026-10-23 M42) — 남 세팅용 옷장 · nonhost_load 로 여럿에게 같은 아바타를 입히면
        // 사람마다 · 되감기마다 통째로 다시 컴파일했다. 폴더 지문(상대 경로 · 수정 시각 · 크기)이 같으면 사본을 주고 uuid 만 바꾼다.
        // 파일을 저장하면 지문이 바뀌어 저절로 다시 컴파일한다
        Path key = folder.toAbsolutePath().normalize();
        long fingerprint = folderFingerprint(key);
        CompiledAvatar cached = COMPILED.get(key);
        if (cached != null && cached.fingerprint == fingerprint) {
            if (trackState) loadState = LoadState.METADATA2;
            CompoundTag copy = cached.nbt.copy();
            copy.getCompoundOrEmpty("metadata").putString("uuid", owner.toString());
            return copy;
        }

        CompoundTag nbt = compileAvatarFolderUncached(folder, owner, trackState);
        if (COMPILED.size() >= COMPILED_MAX)
            COMPILED.clear();
        COMPILED.put(key, new CompiledAvatar(fingerprint, nbt.copy()));
        return nbt;
    }

    private record CompiledAvatar(long fingerprint, CompoundTag nbt) {}

    private static final int COMPILED_MAX = 16;
    private static final Map<Path, CompiledAvatar> COMPILED = new java.util.concurrent.ConcurrentHashMap<>();

    // 순서와 무관한 합 — Files.walk 순서가 바뀌어도 같은 값
    private static long folderFingerprint(Path root) throws IOException {
        long hash = 17;
        try (java.util.stream.Stream<Path> files = Files.walk(root)) {
            for (Path file : (Iterable<Path>) files::iterator) {
                if (!Files.isRegularFile(file))
                    continue;
                long entry = root.relativize(file).toString().hashCode();
                entry = entry * 31 + Files.getLastModifiedTime(file).toMillis();
                entry = entry * 31 + Files.size(file);
                hash += entry * 0x9E3779B97F4A7C15L;
            }
        }
        return hash;
    }

    private static CompoundTag compileAvatarFolderUncached(Path folder, UUID owner, boolean trackState) throws Exception {
        // load as folder
        CompoundTag nbt = new CompoundTag();

        // scripts
        if (trackState) loadState = LoadState.SCRIPTS;
        loadScripts(folder, nbt);

        // custom sounds
        if (trackState) loadState = LoadState.SOUNDS;
        loadSounds(folder, nbt);

        // metadata part 1
        if (trackState) loadState = LoadState.METADATA1;
        Path avatarJsonc = folder.resolve("avatar.jsonc");
        Path avatarJson = folder.resolve("avatar.json");
        String _meta;
        if (Files.exists(avatarJsonc)) {
            _meta = IOUtils.readFile(avatarJsonc);
        } else {
            _meta = IOUtils.readFile(avatarJson);
        }
        AvatarMetadataParser.Metadata metadata = AvatarMetadataParser.read(_meta);

        CompoundTag metaNBT = AvatarMetadataParser.parse(metadata,_meta, IOUtils.getFileNameOrEmpty(folder));
        nbt.put("metadata", metaNBT);
        metaNBT.putString("uuid",owner.toString());

        // models
        CompoundTag textures = new CompoundTag();
        ListTag animations = new ListTag();
        BlockbenchParser2 modelParser = new BlockbenchParser2();

        if (trackState) loadState = LoadState.MODELS;
        CompoundTag models = loadModels(folder, folder, modelParser, textures, animations, "", metadata.loadOptions);
        models.putString("name", "models");

        // apply customizations from metadata
        if (trackState) loadState = LoadState.METADATA2;
        AvatarMetadataParser.injectToModels(metadata, models);
        AvatarMetadataParser.injectToTextures(metadata, textures);

        // return :3
        if (!models.isEmpty())
            nbt.put("models", models);
        if (!textures.isEmpty())
            nbt.put("textures", textures);
        if (!animations.isEmpty())
            nbt.put("animations", animations);
        CompoundTag metadataTag = nbt.getCompoundOrEmpty("metadata");
        if (metadataTag.contains("resources_paths")) {
            loadResources(nbt, metadataTag.getListOrEmpty("resources_paths"), folder);
            metadataTag.remove("resource_paths");
        }

        return nbt;
    }

    private static void loadResources(CompoundTag nbt, ListTag pathsTag, Path parentPath) {
        ArrayList<PathMatcher> pathMatchers = new ArrayList<>();
        FileSystem fs = FileSystems.getDefault();
        for (int i = 0; i < pathsTag.size(); i++) {
            pathMatchers.add(fs.getPathMatcher("glob:".concat(pathsTag.getStringOr(i, ""))));
        }
        Map<String, Path> pathMap = new HashMap<>();
        matchPathsRecursive(pathMap, parentPath, parentPath, pathMatchers);
        CompoundTag resourcesTag = new CompoundTag();
        for (String p:
                pathMap.keySet()) {
            try (FileInputStream fis = new FileInputStream(pathMap.get(p).toFile())) {
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                GZIPOutputStream gos = new GZIPOutputStream(baos);
                int i;
                while ((i = fis.read()) != -1) {
                    gos.write(i);
                }
                gos.close();
                resourcesTag.put(unixifyPath(p), new ByteArrayTag(baos.toByteArray()));
                baos.close();
            }
            catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
        nbt.put("resources", resourcesTag);
    }

    private static String unixifyPath(String original) {
        Path p = Path.of(original);
        String[] components = new String[p.getNameCount()];
        for (int i = 0; i < components.length; i++) {
            components[i] = p.getName(i).toString();
        }
        return String.join("/", components);
    }

    private static void matchPathsRecursive(Map<String, Path> pathMap, Path parent, Path current, ArrayList<PathMatcher> matchers) {
        File f = current.toFile();
        if (f.isFile()) {
            Path relative = parent.toAbsolutePath().relativize(current.toAbsolutePath()).normalize();
            for (PathMatcher m :
                    matchers) {
                if (m.matches(relative)) {
                    pathMap.put(relative.toString(), current);
                    break;
                }
            }
        }
        else {
            for (File fl :
                    current.toFile().listFiles()) {
                matchPathsRecursive(pathMap, parent, fl.toPath(), matchers);
            }
        }
    }

    private static void loadScripts(Path path, CompoundTag nbt) throws IOException {
        List<Path> scripts = IOUtils.getFilesByExtension(path, ".lua");
        if (!scripts.isEmpty()) {
            CompoundTag scriptsNbt = new CompoundTag();
            String pathRegex = path.toString().isEmpty() ? "\\Q\\E" : Pattern.quote(path + path.getFileSystem().getSeparator());
            for (Path script : scripts) {
                String name = script.toString()
                        .replaceFirst(pathRegex, "")
                        .replaceAll("[/\\\\]", ".");
                name = name.substring(0, name.length() - 4);
                scriptsNbt.put(name, LuaScriptParser.parseScript(name, IOUtils.readFile(script)));
            }
            nbt.put("scripts", scriptsNbt);
        }
    }

    private static void loadSounds(Path path, CompoundTag nbt) throws IOException {
        List<Path> sounds = IOUtils.getFilesByExtension(path, ".ogg");
        if (!sounds.isEmpty()) {
            CompoundTag soundsNbt = new CompoundTag();
            String pathRegex = Pattern.quote(path.toString().isEmpty() ? path.toString() : path + path.getFileSystem().getSeparator());
            for (Path sound : sounds) {
                String name = sound.toString()
                        .replaceFirst(pathRegex, "")
                        .replaceAll("[/\\\\]", ".");
                name = name.substring(0, name.length() - 4);
                soundsNbt.putByteArray(name, IOUtils.readFileBytes(sound));
            }
            nbt.put("sounds", soundsNbt);
        }
    }

    private static CompoundTag loadModels(
            Path avatarFolder,
            Path currentFile,
            BlockbenchParser2 parser,
            CompoundTag textures,
            ListTag animations,
            String folders,
            @Nullable BlockbenchParser2.LoadOptions options
    ) throws Exception {
        CompoundTag result = new CompoundTag();
        List<Path> subFiles = IOUtils.listPaths(currentFile);
        ListTag children = new ListTag();
        if (subFiles != null)
            for (Path file : subFiles) {
                if (IOUtils.isHidden(file))
                    continue;
                String name = IOUtils.getFileNameOrEmpty(file);
                if (Files.isDirectory(file)) {
                    CompoundTag subfolder = loadModels(avatarFolder, file, parser, textures, animations, folders + name + ".", options);
                    if (!subfolder.isEmpty()) {
                        subfolder.putString("name", name);
                        BlockbenchCommonTypes.parseParent(name, subfolder);
                        children.add(subfolder);
                    }
                } else if (file.toString().toLowerCase(Locale.US).endsWith(".bbmodel")) {
                    ModelParseResult data = parser.parseModel(avatarFolder, file, IOUtils.readFile(file), name.substring(0, name.length() - 8), folders, options);
                    children.add(data.modelNbt());
                    animations.addAll(data.animationList());

                    CompoundTag dataTag = data.textures();
                    if (dataTag.isEmpty())
                        continue;

                    if (textures.isEmpty()) {
                        textures.put("data", new ListTag());
                        textures.put("src", new CompoundTag());
                    }

                    textures.getListOrEmpty("data").addAll(dataTag.getListOrEmpty("data"));
                    textures.getCompoundOrEmpty("src").merge(dataTag.getCompoundOrEmpty("src"));
                }
            }

        if (!children.isEmpty())
            result.put("chld", children);

        return result;
    }

    /**
     * Tick the watched key for hotswapping avatars
     */
    public static void tick() {
        WatchEvent<?> event = null;
        boolean reload = false;

        for (Map.Entry<Path, WatchKey> entry : KEYS.entrySet()) {
            WatchKey key = entry.getValue();
            if (!key.isValid())
                continue;

            for (WatchEvent<?> watchEvent : key.pollEvents()) {
                WatchEvent.Kind<?> kind = watchEvent.kind();
                if (kind == StandardWatchEventKinds.OVERFLOW)
                    continue;

                event = watchEvent;
                Path path = entry.getKey().resolve((Path) event.context());
                String name = IOUtils.getFileNameOrEmpty(path);

                if (IOUtils.isHiddenAvatarResource(path) || !(Files.isDirectory(path) || name.matches("(.*(\\.lua|\\.bbmodel|\\.ogg|\\.png)$|avatar\\.json)")))
                    continue;

                if (kind == StandardWatchEventKinds.ENTRY_CREATE && !IS_WINDOWS)
                    addWatchKey(path, KEYS::put);

                reload = true;
                break;
            }

            if (reload)
                break;
        }

        // reload avatar
        if (reload) {
            FiguraMod.debug("Detected file changes in the Avatar directory (" + event.context().toString() + "), reloading!");
            AvatarManager.loadLocalAvatar(lastLoadedPath);
        }
    }

    public static void resetWatchKeys() {
        lastLoadedPath = null;
        for (WatchKey key : KEYS.values())
            key.cancel();
        KEYS.clear();
    }

    /**
     * register new watch keys
     *
     * @param path the path to register the watch key
     * @param consumer a consumer that will process the watch key and its path
     */
    protected static void addWatchKey(Path path, BiConsumer<Path, WatchKey> consumer) {
        if (watcher == null || path == null || path.getFileSystem() != FileSystems.getDefault())
            return;

        if (!Files.isDirectory(path) || IOUtils.isHidden(path))
            return;

        try {
            WatchEvent.Kind<?>[] events = {StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_DELETE, StandardWatchEventKinds.ENTRY_MODIFY};
            WatchKey key = IS_WINDOWS ? path.register(watcher, events, com.sun.nio.file.ExtendedWatchEventModifier.FILE_TREE) : path.register(watcher, events);

            consumer.accept(path, key);

            List<Path> children = IOUtils.listPaths(path);
            if (children == null || IS_WINDOWS)
                return;

            for (Path child : children)
                addWatchKey(child, consumer);
        } catch (Exception e) {
            FiguraMod.LOGGER.error("Failed to register watcher for " + path, e);
        }
    }

    public static Path getLastLoadedPath() {
        return lastLoadedPath;
    }

    public static String getLoadState() {
        return loadState.name().toLowerCase(Locale.US);
    }

    public static String getLoadError() {
        return loadError;
    }

    private enum LoadState {
        UNKNOWN,
        SCRIPTS,
        SOUNDS,
        MODELS,
        METADATA1,
        METADATA2
    }
}
