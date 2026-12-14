package org.figuramc.figura.commands;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import net.minecraft.network.chat.Component;
import org.figuramc.figura.FiguraMod;
import org.figuramc.figura.utils.FiguraClientCommandSource;
import org.figuramc.figura.utils.PerfProbe;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 렌더 비용 재기.
 * <pre>
 *   /figura perf [초]   기본 10초 — 아바타별 ms/프레임 표를 figura/perf/ 와 로그에
 *   /figura perf size   불러온 아바타마다 면 · 파츠 · 텍스처 · 애니 수
 * </pre>
 * 채팅에는 파일 이름 한 줄만(명령을 친 본인 화면에만 — 촬영 화면에 표를 띄우지 않는다).
 */
class PerfCommand {

    public static LiteralArgumentBuilder<FiguraClientCommandSource> getCommand() {
        LiteralArgumentBuilder<FiguraClientCommandSource> cmd = LiteralArgumentBuilder.literal("perf");
        cmd.executes(ctx -> run(ctx.getSource(), 10));
        cmd.then(RequiredArgumentBuilder.<FiguraClientCommandSource, Integer>argument("seconds", IntegerArgumentType.integer(1, 120))
                .executes(ctx -> run(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "seconds"))));
        cmd.then(LiteralArgumentBuilder.<FiguraClientCommandSource>literal("size").executes(ctx -> size(ctx.getSource())));
        return cmd;
    }

    private static int run(FiguraClientCommandSource source, int seconds) {
        if (!PerfProbe.begin(seconds, source::figura$sendFeedback)) {
            source.figura$sendError(Component.literal("figura perf: already measuring"));
            return 0;
        }
        source.figura$sendFeedback(Component.literal("figura perf: measuring " + seconds + " s"));
        return 1;
    }

    private static int size(FiguraClientCommandSource source) {
        String text = PerfProbe.sizeReport();
        String name = "size_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".txt";
        String where = PerfProbe.write(name, text);
        FiguraMod.LOGGER.info("[figura perf size]\n{}", text);
        source.figura$sendFeedback(Component.literal("figura perf size -> " + where));
        return 1;
    }
}
