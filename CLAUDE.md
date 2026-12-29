# Figura 0.1.6 (MC 1.21.8) — 커스텀 포크

Figura 0.1.5-1.21.8 포팅본을 베이스로 0.1.6 기능 + FSB(서버 클라우드) 클라이언트를 이식한
**자체 생태계 전용 포크**. 공식 Figura/FSB와 와이어 호환되지 않는다 (아래 프로토콜 변경 참고).

## 빌드

- **반드시 JDK 21**: `JAVA_HOME="C:\Program Files\Java\jdk-21"` 지정 후 `./gradlew :fabric:build`
  (시스템 기본 JDK 25는 Gradle 8.11과 비호환 — "Unsupported class file major version 69" 에러)
- Fabric 전용 (forge/neoforge는 settings.gradle에서 주석 처리됨)
- 산출물: `fabric/build/libs/figura-<mod_version>+1.21.8-fabric-mc.jar` — 버전은 `gradle.properties` (2026-10-28 지금 `0.1.6.8` · 26.3 가지 `0.1.6.11+26.3`) · 옛 이름 `figura-0.1.6+1.21.8-fabric-mc.jar` 는 낡은 산출물
- 짝꿍 서버 플러그인: `../figura_fsbplugin_internal` (플러그인과 **반드시 같이 배포** — 프로토콜 변경 시 특히)

## ★ GitHub 저장소 — 이 작업본을 그대로 올린다 (2026-10-10 — 🙋 규칙 변경)

이 폴더가 GitHub `kwangsoo-assemble/MCmod_Figura_quadaFork` 의 **작업본**이다 — 한글 주석 · 이 CLAUDE.md 까지 그대로 올라간다.
옛 «공개판» 사본(`figura_core_but_ai_edited` — 같은 코드에 주석만 영어)은 2026-10-10 에 없앴다 — 그 이력은 이 저장소에 합쳐 두었다.

- 매듭마다 로컬 커밋 → `python ../../../mc_content_production/projects/mc_repositories/tools/repos.py publish core` 로 푸시한다
  (세션이 자동으로 한다 · `--force` 금지 · 원격이 앞서 있거나 README 동기가 빨가면 멈춘다 — 하네스 `CLAUDE.md` 「외부 저장소 — mc_repositories」).
- README.md 는 영어 겉장(짧게)이고 자세한 것은 GitHub 위키다 — 위키 원본은 하네스 `projects/mc_repositories/wiki/MCmod_Figura_quadaFork/`. 기능을 바꾸면 그 장 · `History.md` 를 고치고
  `repos.py wiki core`(README 는 표 · 기능 목록이 바뀔 때만). 원본 README 는 `README.upstream.md`.
- 레포 이름 규칙 — `MCmod_` / `MCplugin_` + 프로젝트 이름 (+ 포크는 `_quadaFork`). 버전은 `기본버전.N` — 업스트림 버전 뒤 넷째 자리가 포크 판 번호다(2026-10-23 M41 · 그 전 꼬리 `-but-ai-edited.N`).
- ★ **버전 · 릴리스** (🙋 2026-10-10 «기능 업데이트 할때마다 버전명 올리는 처리»): jar 에 들어가는 코드가 바뀌면 `gradle.properties` 의 `mod_version` 를 올린다 —
  포크는 `기본버전.N` 의 **N+1**(원본 버전이 바뀌면 원본을 따르고 `.1` 부터). 그 작업의 **첫 코드 수정과 함께** 올리고(같은 작업의
  시험 배포는 같은 버전) → 빌드 · 배포 · 이 PC 시험 통과 → 그 턴에 `repos.py release core`(태그 + GitHub Release 에 jar). 문서만 바뀌면 안 올린다.
  안 올리면 `repos.py status` 가 `VERSION_STALE` · 올리고 안 내면 `UNRELEASED` 로 빨갛다.
  ⚠ 애드온(Silly · FiguraSVC · ShaderFX · Flashback)의 `.libs` 코어 jar 참조(빌드 설정)는 **그 애드온이 새 공개 API 를 쓸 때만** 바꾼다
  (아래 «이 포크에 의존하는 애드온 모드» — 0.1.6.5 · 0.1.6.6 은 안 바꿨다) · FSB ↔ 코어 비교는 꼬리를 뗀다(`FiguraMod.COMPARE_VERSION`)라 N 만 올려도 짝은 안 깨진다
- 원본 CI(`.github/workflows`) · 이슈 양식 · 후원 링크(`FUNDING.yml`)는 뺐다 — 우리 레포에서 돌면 안 된다(옛 공개판도 뺐다).
- `server-common/` 은 FSB 작업본(`../figura_fsbplugin_internal`)이 원본이다 — 고치면 여기로 복사한다(두 쪽이 다르면 통신이 깨진다).
- `kr/asmbl/figuracontroller/protocol/` 은 FiguraController(`../../plugins/FiguraController`)가 원본이다 — 거기서 고치고 복사한다.

## 모듈 구조

- `common/` — 본체. `org.figuramc.figura.server.*`(클라 FSB 글루 + s2c 핸들러 21종),
  `backend2/FSB.java`(FSB 클라 코어), `lua/api/ServerPacketsAPI.java`(`server_packets` Lua 전역)
- `server-common/` — FSB 공유 프로토콜(패킷/유틸). **원본은 FiguraFSB 프로젝트**이며
  수정 시 그쪽에서 고치고 이 프로젝트로 `src` 통째 복사 동기화한다 (양쪽 불일치 = 와이어 파손).
  루트 build.gradle에서 loom 제외 가드 처리됨 (순수 Java 모듈).
- `fabric/` — FSBFabric/FabricNetworking(PayloadTypeRegistry 등록), FiguraModFabric에 수신기 등록

## 적용된 업데이트 이력

1. **0.1.6 기능 이식** (0.1.6-1.21.4 → 이 프로젝트, 5단계): 설정/언어 → Lua QoL(Vec `__div` static화,
   연산자 에러메시지) → PermissivePath → 뱃지 → **Blockbench 파서 리라이트**(BlockbenchParser2, V4/V5
   포맷, Keyframe lazy compile)
2. **FSB 클라 이식**: 공식 repo 1.20.6 브랜치(pre-FSB 커밋 35d1b591 대비 diff로 델타 추출)에서 이식.
   NetworkStuff에 Destination(BACKEND/FSB/BOTH/FSB_OR_BACKEND) 업로드 분기, Wardrobe 업로드/삭제
   컨텍스트 메뉴, StatusWidget 5번째 상태(FSB 연결), EditServerScreen FSB 체크박스
3. **비호스트 서버패킷 확장(자체)**: `CustomFSBPacket`에 avatarOwner UUID 필드 추가.
   ServerPacketsAPI의 isHost 가드 제거 → 타 플레이어 아바타도 server_packets 송수신 가능
4. **Flashback 리플레이 호환(R1)**: `compat/FlashbackCompat`(리플렉션 soft-dep,
   `Flashback.isInReplay()`), `ConnectedPacketHandler` 가드를 `connected()||isInReplay()`로 완화
   → 재생 중 녹화된 FSB 서버패킷이 아바타에 정상 전달
5. **UI 자잘한 픽스**(`gui/widgets/StatusWidget.java`): FSB 연결 상태(인덱스 4)를 메인 클라우드
   연결과 **동일하게** 보이도록 — `STATUS_INDICATORS` 를 `"-*/+#"` → `"-*/++"`(아이콘 `+` 공유),
   `TEXT_COLORS` 인덱스 4를 BLUE → **GREEN**(툴팁 `status.backend.4` 색상).
   두 상수는 StatusWidget 안에서만 쓰이므로 여기만 고치면 된다.

6. **FSB 아바타 배포 결함 수정** (2026-09-04): `fromFSB` 가변 플래그를 없애고 **해시 출처를
   `AvatarSource` enum 으로 명시 전달**. 예전에는 `FSB.applyUserData` 가 `loadData` 를
   `fromFSB(true)` 보다 먼저 불러 **FSB 해시로 공식 클라우드를 치고**, 그 응답을 FSB 해시 이름으로
   캐시에 저장했다(= 레거시 아바타가 되살아남). 캐시는 `AvatarSource` 접두어로 네임스페이스 분리
   (`OFFICIAL` 은 빈 접두어 → 기존 공식 캐시 파일명 불변). `FSB.acceptDataChunk` 의 누락 `return` 2개도 수정.
   ⚠ **업스트림 병합 후 `grep -rn fromFSB` 가 0건인지 확인할 것** — 되살아나면 버그가 부활한다.
   정본: 하네스 `knowledge/shared/fsb_avatar_distribution.md`
7. **파츠별 바닐라 발광 + 1인칭 아이템 피벗** (2026-09-04):
   - `PartCustomization.glow`/`glowColor` (nil=상속·값=덮어쓰기, **`light`/`overlay` 패턴**).
     ⚠ `color` 처럼 곱셈 누적하면 안 된다 — 사용자 요구가 "간섭 없는 덮어쓰기" 다.
   - `ImmediateAvatarRenderer` 에 3번째 아웃라인 패스. Lua: `setGlow`/`setGlowColor`(+게터).
   - `LevelRenderer.collectVisibleEntities` 반환값을 믹스인으로 열어 `entity_outline` 후처리를 강제.
     ⚠⚠ **`shouldEntityAppearGlowing` 은 절대 건드리지 마라** — `OutlineBufferSource` 로 감싸이면
     `setColor` 가 no-op 이라 **파츠별 색이 팀 색 하나로 뭉개진다.**
   - 바닐라 갑옷·아이템은 `RenderUtils.pivotGlowBuffer`/`vanillaPartGlowBuffer` 로 감싸 아웃라인에 흘린다.
   - 1인칭: `LevelRendererMixinFabric` 이 월드 패스 뒤 아이템 피벗 큐를 소비해 손 아이템을 그 자리에 그린다(27 에서 `FirstPerson` · HUD 로 넓힘).
     (**갑옷은 미구현** — 1인칭은 `LivingEntityRendererMixin.preRender` 가 `ci.cancel()` 로
      레이어 루프를 통째로 막고, `calculatePartMatrices` 에는 `savePivotTransform` 이 없다)

   ★★ **`RenderUtils.figura$inLevelPass`** — 아웃라인 타겟 유효 구간 가드.
   `avatar.renderMode` 로 판정하면 **안 된다**: Iris 가 `renderEntities` 를 대체하면
   `renderMode = RENDER` 를 세팅하는 `@ModifyArg` 가 발화하지 않아 레이어 시점에 `OTHER` 로 남는다
   (인게임 실측). 이 가드를 빼면 GUI·HUD 에서 **NPE 크래시**다.

8. **1인칭 스컬 `partToWorldMatrix` 좌표 멈춤 수정** (2026-09-11):
   `Avatar.skullRender` 가 `allowMatrixUpdate` 를 **직전 패스에서 물려받고** 있었다.
   3인칭은 엔티티 루프가 내 플레이어를 그리며 `worldRender()` 가 true 로 켜 두어 우연히 맞았고,
   1인칭은 `collectVisibleEntities` 가 카메라 엔티티를 제외해(`!isDetached()`) 그 지점이 아예 없다
   → `renderEntities` 안에서 그려지는 스컬(**아이템 디스플레이**·아이템 프레임·드롭 아이템)의
   `savedPartToWorldMat` 이 통째로 멈춰 직전 3인칭 값에 박제됐다.
   ★★ 같은 1인칭이어도 스컬 **블럭**은 멀집하게 동작했다 — `renderBlockEntities` 가
   `firstPersonWorldRender`(allowMatrixUpdate 를 true 로 켜는 곳, `checkPoseStack` ordinal 0) **뒤**라서다.
   증상이 반쪽만 나타나 오진하기 쉽다.
   ⇒ 이제 물려받지 않고 **`RenderUtils.figura$inLevelPass`** (레벨 메인 패스 안인가)로 직접 판정한다.
   ⚠ GUI·인벤토리·워드로브·1인칭 손 아이템은 그 밖이라 **예전처럼 갱신하지 않는다** —
   그 포즈스택은 카메라 상대 월드 좌표가 아니라 쓰면 월드 위치가 오염된다.
   (`LevelRenderer` 에 `renderItemInHand` 호출이 없음을 바이트코드로 확인 — 손은 `GameRenderer` 쪽)
   ⚠ 공개 API 변경 없음 → 애드온 재빌드 불필요.

9. **1인칭 프롭의 글린트가 안 보이던 문제 수정** (2026-09-14, ✅ 인게임 검증 완료 · ⓘ 0.1.6.7 에서 걷어 냄 — 26):
   글린트 3종은 전부 `RenderPipelines.GLINT` 을 쓰고, 그 파이프라인은
   **`EQUAL_DEPTH_TEST` + `POSITION_TEX`(색 속성 없음)** 이다. 그런데 템플릿이 1인칭 프롭
   큰브에 앞렌더 마커 `#FFFFFB` 를 칠하고, 사내 BSL 포크가 `gbuffers_entities.vsh` 에서
   그걸 보고 **본체의 깊이만** `z*0.001` 로 당긴다 → 글린트의 EQUAL 이 영원히 불일치 → 전량 discard.
   ★ 즉 *"1인칭이라서"* 가 아니라 *"앞렌더 마커가 칠해진 파츠라서"* 다 (3인칭 main 모델은 마커가 없다).

   **최종 해법 — 깊이를 버리지 말고, 순위를 글린트 프로그램에도 전달해 같은 식으로 당긴다.**
   통로는 **글린트 텍스처 행렬의 빈 칸**(`m32` = z 이동)이다.
   - 바닐라 글린트 셰이더는 `(TextureMat * vec4(UV0,0,1)).xy` 만 쓴다 → **행 2는 버려진다.**
     `setupGlintTexturing` 은 `translation(-f,g,0)` → `rotateZ` → `scale` 뿐이라 그 칸은 **항상 0**.
   - 모드: `FiguraRenderType.frontGlintTexturing` 이 **바닐라 상태를 먼저 돌린 뒤** 그 행렬을 복사해
     `m32 = layer` 만 찍는다. ⚠ 스크롤 속도·각도를 직접 베끼지 마라 — 모양이 갈라진다.
   - 셰이더팩 `gbuffers_armor_glint.vsh`: `int frontLayer = int(gl_TextureMatrix[0][3][2] + 0.5);`
     이후 `gbuffers_entities.vsh` 와 **상수·식이 동일한** 압축을 건다.
   - ★ **파이프라인은 바닐라 `RenderPipelines.GLINT` 인스턴스 그대로** 쓴다 —
     Iris 가 `coreShaderMap` 에서 인스턴스로 바로 찾아 **매칭 문제가 원천적으로 없다.**
     `assignPipeline` 도 자체 코어 셰이더도 필요 없다.
   - 순위 1~3 × 글린트 3종 = 렌더타입 9개. ⚠ 행렬은 **배치 단위**라 순위별로 갈라져야 한다.
   ⚠ 발동 조건은 *마커색 + 셰이더팩 켜짐* 둘 다 — `RenderTypes#frontLayerGlint`.
   ⚠ 판정은 **`customization.color`(primary 슬롯)** 으로 한다 (깊이를 당기는 것은 *본체* 의 정점색).
   ⚠ 바닐라 아이템·갑옷은 그 칸이 0 이라 **영향 없다.**

   ★★ **두 번 틀렸다 — 둘 다 되돌리지 마라.**
   ① **깊이 테스트를 `NO_DEPTH_TEST` 로 끄는 방식** — 인게임에서 글린트 뒷면까지 가산돼
     본체를 덮었고, 같이 당겨진 다른 프롭 파츠에 가려야 할 부분이 안 가려졌다.
     깊이를 무시하는 순간 가림 관계가 통째로 사라진다 (컴링만 켜서는 둘째가 안 잡힌다).
   ② **정점 포맷을 `POSITION_TEX_COLOR` 로 올려 `gl_Color` 로 보내는 방식** —
     Iris `ShaderKey.GLINT` 에 정점 포맷이 **`POSITION_TEX` 로 박혀 있어**, 포맷이 다르면
     `findBestMatch` 가 **프로그램 id 만 맞추는 마지막 단계**로 떨어진다.
     그 경우 **Color 가 바인딩되지 않아 `gl_Color` 가 항상 흰색**이라 분기가 죽는다.
     ⇒ 진단 단서는 로그의 `Found *decent* program match for ...` 경고 한 줄이다.
     (`"perfect" → "okay" → "fine" → "*decent*"` 순으로 내려간다. **decent = 포맷 불일치**)

   셰이더 계약 정본: 하네스 `knowledge/misc/shaderpack_system.md` §3.3
   (앞렌더 분기가 **entities·block·armor_glint 세 파일**이라는 사실과 압축식 일치 규칙 포함).

10. **`nonhost_load` pin + `netlock` — 네트워크 아바타 덮어쓰기 방지** (2026-09-22, 🙋 리플레이 실측 요구):
    `/figura nonhost_load <p> <path>` 로 남에게 로컬 아바타를 입혀도 **몇 프레임 뒤 클라우드 아바타가 덮어썼다.**
    - ★★ 원인 ①: 옛 구현(SillyPlugin)이 `clearAvatars()` 만 부르고 **`FETCHED_USERS` 표식을 되돌리지 못했다**(비공개).
      다음 렌더의 `getAvatarForPlayer` → `fetchBackend` 가 백엔드를 다시 쳤다. 호스트의 `loadLocalAvatar` 는
      clear 직후 `FETCHED_USERS.add` 를 하므로 멀쩡했다 — **같은 순서를 남에게도** 적용해야 했다.
      (`set_avatar` 디버그 명령도 같은 결함이었다 — 같이 고침)
    - 원인 ②: 그 뒤로도 웹소켓 `event`(reloadAvatar) · FSB `S2CConnected`/`S2CNotify`(clearAvatars) · 비동기 응답
      (`UserData.loadData` / `loadAvatar`) 이 언제든 다시 덮는다. **리플레이는 녹화된 FSB 패킷을 재생·탐색마다 되풀이**한다.
    - 해법 — `AvatarManager` 에 두 겹의 스위치. **네트워크 진입점은 전부 `acceptsNetworkAvatar(uuid)` 를 본다**
      (`UserData.loadData` · `NetworkStuff.getAvatar` 콜백 · `FSB.AvatarInputStream` 완료 · `clearAvatarsFromNetwork` ·
      `reloadAvatarFromNetwork`). 캐시 저장은 그대로 하고 **적용만** 막는다.
      · **pin** (사용자별) — `loadLocalAvatarFor(uuid, path)` 가 건다. 무엇이 지워도 `fetchBackend` 가 pin 된 경로에서 되살린다.
        `reloadAvatar(pinned)` 는 그 경로를 다시 컴파일한다(호스트 `!localUploaded` 와 같은 뜻).
      · **netlock** (전역) — `/figura netlock on|off|status`. 새 userdata 요청을 보내지 않고 네트워크발 삭제·리로드를 무시한다.
      · 둘 다 **월드를 나갈 때만** 풀린다 (`MinecraftMixin.clearLevel` → `resetPinsAndLock`). Flashback 종료도 `Minecraft.disconnect`
        를 타므로(jar 바이트코드 `MixinMinecraft` 확인) 리플레이를 나가면 풀린다.
        ⚠ `clearAllAvatars()` 는 풀지 **않는다** — FSB 핸드셰이크·권한 화면·`/figura reload all` 이 in-world 에서 부르기 때문.
    - ★ `LocalAvatarLoader.loadAvatar(path, target)` — **핫리로드 감시는 호스트 전용**이 됐다. 옛 구현은 남의 아바타를 컴파일하며
      `resetWatchKeys()` 로 호스트 감시를 끊고 남의 폴더를 감시했다 → 그 폴더를 고치면 `tick()` 이 **호스트 경로를 호스트에게** 다시 입혔다.
    - 명령은 코어로 **이관**: `commands/NonhostLoadCommand`(`nonhost_load` · `nonhost_unload <p|all>`) · `commands/NetlockCommand`.
      SillyPlugin 에서 제거(`SillyCommands.nonhostLoad` + 접근자 믹스인 2개). ⚠ **양쪽에 두면 안 된다** — Brigadier 가 같은 이름 리터럴을
      합치고 **나중 등록(SillyPlugin)이 이겨서** 버그가 부활한다.
    - 공개 API 추가(`AvatarManager.loadLocalAvatarFor/unpinAvatar/isPinned/getPinnedAvatars/setNetworkLocked/isNetworkLocked/
      acceptsNetworkAvatar/clearAvatarsFromNetwork/reloadAvatarFromNetwork/resetPinsAndLock`) → SillyPlugin `.libs` 재복사 + 재빌드 필요(했음).
    - **셀렉터** (🙋 같은 날 추가 요구 — *"`@a` 같은 엔티티 셀렉터 구성 가능해?"*): `nonhost_load`/`nonhost_unload` 의 target 에
      `@s @p @r @a @e @n` + `[type name team gamemode distance x y z dx dy dz x_rotation y_rotation limit sort]` 를 받는다.
      ★ **바닐라 셀렉터는 어디서도 못 쓴다** — `EntitySelector.findEntities` 가 `CommandSourceStack`(서버)을 요구하고, 클라 명령은
      싱글에서도 통합 서버(다른 스레드·다른 월드)에 못 닿으며, Flashback ReplayServer 에는 관전자뿐이다(엔티티는 클라 재구성).
      ⇒ 문법만 빌려 **클라가 아는 것**으로 푼다: `utils/selector/SelectorSpec`(순수 파서·판정, brigadier 만 의존 —
      오프라인 테스트 60건 통과) + `ClientSelector`(후보 수집: 월드 엔티티 + **탭리스트에만 있는 플레이어**, gamemode 는 `PlayerInfo`,
      team 은 동기화된 스코어보드). 클라가 모르는 `tag scores nbt level advancements predicate` 는 **에러**로 막는다(조용한 빈 결과 금지).
      `commands/TargetArgumentType` 이 `@a[limit=2, sort=nearest]` 처럼 대괄호 안 공백을 통째로 읽는다(`word()` 는 공백에서 끊겼다).
      ⚠ 아바타는 **플레이어에게만** 붙는다 — `@e` 가 고른 몹은 건너뛰고 개수를 알린다. `@a` 는 바닐라처럼 **본인 포함**
      (`@a[name=!내이름]` 으로 뺀다). 셀렉터 부피 `dx` 는 바닐라와 같이 `[x, x+dx+1)` 이다.

11. **블록 외곽선 색 인자 순서 복구** (2026-09-25, `2dd5b0a`, ✅ 인게임 확인): `LevelRendererMixin.renderHitOutline` 이
    `ARGB.colorFromFloat` 에 (r, g, b, a) 로 넘겼다 — 1.21.8 시그니처는 **(alpha, red, green, blue)** 다.
12. **버전 프리릴리스 꼬리** (2026-09-26, `79d35ee`, ✅ 인게임 확인): `0.1.6-but-ai-edited.1` (업스트림 요청 — semver 프리릴리스로 구분).
    **비교는 꼬리를 뗀 판**으로 한다(`FiguraMod.COMPARE_VERSION` — `Avatar.getVersionStatus` · `NetworkStuff.checkVersion` · 옷장) —
    SemVer 로 `0.1.6-x < 0.1.6` 이라 그대로 두면 공식 0.1.6 을 새 버전으로 본다. ⚠ 의존 조건은 `>=0.1.6-` 로 적는다(Chat-Heads 가 그렇게 바뀌었다).
13. **몹(CEM) 아바타 — 누수 수정 + `/figura cem build`** (2026-09-27, 하네스 `projects/entity_avatar_template` P1 · P2′):
    - 누수(`c6c3c84`): 1.21.8 클라는 지운 엔티티를 조회 목록에서 바로 빼서 `getEntity` 가 **null** 을 준다 — 정리 조건이
      `isRemoved()` 뿐이라 죽은 몹의 아바타가 `LOADED_CEM` 에 남아 계속 돌았다. null 도 사라짐으로 보고 `clean()` 까지 부른다.
    - `/figura cem build <폴더>` (`commands/CemCommand`): `<폴더>`(또는 바로 아래 하위 폴더마다)의 `cem.json`
      `{"entity": "<종류>" | [...]}` 을 읽어 컴파일 → `figura/cem_out/<ns>/<type>.nbt` → **그 파일을 다시 읽어** `CEM_AVATARS` 에 넣고
      그 종류의 `LOADED_CEM` 만 내린다(`AvatarManager.clearCEMAvatars(types)` 새 오버로드). F3+T 하면 리소스팩 판으로 돌아간다.
      리소스팩에는 **안 쓴다** — 배치는 하네스 배포 도구 몫(외부 변경 가드).
    - `/figura cem status`: 종류별로 지금 돌고 있는 CEM 아바타 수(`AvatarManager.countCEMAvatars`).
      ★ 몹 아바타는 **처음 그려질 때** 로드되고 **F3 에는 안 나온다**(`DebugScreenOverlayMixin` 은 로컬 아바타 줄뿐) ·
      `/figura debug` 도 로컬 아바타만 적는다 — 몇 마리에 실제로 붙었는지 · 누수 수정이 도는지는 이것으로만 본다.
    - `LocalAvatarLoader.loadAvatar` 안의 컴파일을 `compileAvatarFolder(folder, owner, trackState)` 로 **떼어 냈다**(동작 같음 —
      `trackState=false` 면 옷장의 로드 단계 표시를 안 건드린다). 컴파일은 `async` 큐에서 돈다(**public 으로 바꿈**) —
      `LuaScriptParser` 가 정적 `error` 플래그를 가져 컴파일이 겹치면 안 된다.
    - ⚠ 인게임 확인은 B0(몹 아바타 부하 측정) 때 — 그때까지 몹 아바타가 없다.
14. **FSB 스트림 시작 패킷 수신기** (2026-09-28, 하네스 `projects/mc_repositories`): 서버가 아바타 스트림마다 먼저 보내는
    `figura:s2c/stream/init`(`S2CInitializeAvatarStreamPacket`)은 **원본 1.20.6 부터 클라 수신기가 없었다** — 형식만 등록돼 있어
    바닐라 `ClientPacketListener.handleUnknownCustomPayload` 가 아바타를 받을 때마다 `Unknown custom packet payload` WARN 을 찍었다.
    전달은 멀쩡했다 — 받을 자리는 `FSB.getAvatar` 가 요청 **전에** streamId 로 만들고, 데이터 조각이 그 id 로 붙는다
    (2026-09-28 실측: 경고 10번 모두 같은 초에 `fsb_<해시>.nbt` 저장 · 서버 원본과 내용 같음).
    - `S2CInitializeAvatarStreamPacketHandler`(새)가 받기만 하고 디버그 로그를 남긴다. 클라 전용 — `server-common` · 와이어 · 공개 API 변화 없음(애드온 재빌드 불필요).
    - ⚠ 실린 ehash 로 스트림 끝 소유권 검사(`FSB.AvatarInputStream` — 원본부터 비교값을 자기 키로 채워 늘 참)를 되살리지 말 것.
      자기 아바타 소유권은 `applyUserData` 가 이미 본다 · 서버 소유 기록이 장착 기록과 어긋나면 자기 아바타가 거부되는 경로만 생긴다.
15. **몹(CEM) 아바타 — 바닐라 통째 숨김 · 이름표 숨김** (2026-09-28, 하네스 `projects/entity_avatar_template` P4 · P5):
    - P4 (`LivingEntityRendererMixin`): 몹 아바타가 `vanilla_model.ALL` 을 숨기면(`getVisible() == false`) 바닐라 **몸**(`renderToBuffer`)과
      **모든 레이어**(`shouldRenderLayers`)를 호출 자리에서 건너뛴다. 전에는 파츠 숨기기(`VanillaModelProvider`)라 사람형 모델만 숨었고
      드라운드 · 스트레이 · 보그드의 겉옷(`DrownedOuterLayer` · `SkeletonClothingLayer` — 자기 모델을 가진 레이어)과 주민 같은 비사람형 몹은 남았다
      (🙋 2026-09-28 인게임: «스트레이 · 보그드 · 드라운드는 겉레이어가 안 숨는다»). 그림자 · 이름표 · 끈 · 아바타 파츠(피격 붉은빛)는 그대로.
      플레이어 아바타는 안 바꾼다(`PlayerRenderState` 제외). ⓘ 원래 있던 `@ModifyArg customOverlay` 는 같은 호출을 두 번 잡지 않으려고 `@WrapOperation` 안으로 합쳤다(동작 같음).
    - P5 (`EntityRendererMixin.setupAvatar`): 몹 아바타의 `nameplate.ENTITY:setVisible(false)` 가 이제 먹는다 — 전에는 `PlayerRendererMixin` 만
      `visible` 을 봐서 몹 이름표는 못 숨겼다. 조건은 플레이어 쪽과 같다(설정 `entity_nameplate` > 0 · panic 아님 · 이름표 편집 권한).
    - 확인: `:fabric:build` 성공(JDK 21) · refmap 에 두 대상의 1.21.8 중간 이름(`method_62100` · `method_62483` · `method_3926`) · 믹스인 처리기 새 경고 0.
      ⚠ 인게임 확인 전(배포는 🙋 승인 뒤).
16. **글 태스크 · 이름표 바깥선이 안 보이던 것 · 바깥선을 켜면 `setOpacity` 가 안 먹던 것** (2026-10-07, 하네스 `projects/부라더_부캉이` BR115 ·
    `projects/mc_repositories` M13 — `de1f11f` · 2026-10-07 07:30 두 프로필 배포 · 공개판 `9cc2ff8` · ⚠ 인게임 확인 전):
    - ★★ 원인 — 1.21.8 `Font.drawInBatch8xOutline` · `Font$PreparedTextBuilder` 는 받은 색의 알파를 **그대로** 쓴다(`getTextColor` = `ARGB.color(ARGB.alpha(color), 스타일색)`).
      옛 판의 `adjustColor`(알파 0 → 불투명)가 없어졌다. `setOutlineColor` 는 `ColorUtils.rgbToInt` 로 **알파 0** 색을 만들고 기본값 `0x202020` 도 알파 0 이라
      바깥선 글리프가 `rendertype_text.fsh` 의 `color.a < 0.1 → discard` 에 다 버려졌다. 게다가 `TextTask` 는 8벌 호출의 본문 색을 `-1` 로 고정했다.
      (javap — loom 캐시 1.21.8 jar. GUI 는 같은 계약인데 `GuiGraphics.drawString` 이 알파 0 이면 곧바로 return 한다)
    - `TextTask.render` — 바깥선 색 = (글 알파 ^ `OUTLINE_ALPHA_POW`(8)) + 바깥선 RGB · 본문 = `op` · 시스루면 8벌 호출의 본문은 알파 0(본문은 시스루 호출이 한 번만 그린다).
      ★ 곡선 까닭 — 8벌이 본문 **밑에** 겹쳐(글자 속을 거의 다 덮는다) 반투명 글 속이 바깥선 색으로 탁해진다. 그리는 순서로 막는 길은 Iris 일괄 그리기 · HUD 에서 못 믿는다
    - `EntityRendererMixin.drawWithOutline` — 이름표 바깥선 색에 본문 색(바닐라 `-1`)의 알파를 붙인다
    - GUI 는 이식 때 `UIHelper.adjustColor` 로 이미 보정돼 있다(모든 `drawString` · `renderOutlineText`) — 해당 없음
    - ⓘ `glow_outline_fix`(한글 바깥선 두께 — 같은 8벌 람다 `method_37297` 를 감싼다)가 이제 글 태스크 · 이름표에도 같이 먹는다
    - ⚠ 기본 바깥선 `0x202020` 은 R=0x20 — 사내 코어 텍스트 셰이더는 R ≤ 0x2F 를 효과 비트로 읽는다(하네스 `knowledge/shared/core_effects.md` §1) → 사내 아바타는 R ≥ 0x30 색을 준다
    - 공개 API 변경 없음 → 애드온 재빌드 불필요 · Lua 문서 `text_task.set_opacity` 에 곡선 한 줄
    - 확인: `:fabric:build` 성공(JDK 21) · 믹스인 처리기 새 경고 0 · 재매핑 jar javap(8벌 호출 인자 · `ARGB` → `class_9848`) · 배포 md5 `a875efed…` = 빌드

17. **`entity:getVariable` · `world.avatarVars()` — 깊은 복사를 «읽기 전용 뷰» 로** (2026-10-09, 하네스 `projects/figura_controller` FC4 · ⚠ 인게임 확인 전):
    - ★★ 원인 — 두 API 가 `new ReadOnlyLuaTable(storedStuff)` 를 **부를 때마다** 만들었고, 그 생성자는 원본 전체를 재귀로 깊은 복사한다.
      키 하나(`getVariable("hitboxes")`)를 읽어도 그 아바타가 store 한 것 전부를, `avatarVars()` 는 **모든 아바타의 것 전부**를 복사했다.
      템플릿 아바타는 클릭마다(히트박스 · 입력 · 래그돌 잡기) `world.avatarVars()` → `pairs` → `store["hitboxes"]` 를 돈다.
      (오프라인 실측: 값 10만 개짜리 store 에서 키 하나 — 원본 읽기 118,007 → 2 · 할당 3.1 MB → 1.3 KB · 1.2 ms → 73 ns)
    - `lua/ReadOnlyLuaView`(새) — 원본을 **복사하지 않고** 감싼다. 읽기(rawget · get · next · inext · 길이 · keys)는 원본에 raw 로 맡기고
      테이블 값만 그 자리에서 뷰로 감싼다(게으르게). 쓰기(set · rawset · hashset · insert · remove · setmetatable)는 `table is read-only`.
      같은 뿌리 안에서는 같은 원본에 같은 뷰를 준다(`t.a == t.a` · 순환) — 캐시는 키 · 값 모두 약한 참조라 쌓이지 않는다.
      ★ 덤 — 옛 복사는 두 단 이상 순환(`a.b.a == a`)에서 StackOverflowError 였다. 뷰는 게으르니 문제없다.
    - ⚠ **의미 변화 — 스냅샷이 아니라 살아 있는 뷰다.** 들고 있으면 그 아바타가 나중에 바꾼 store 가 보인다.
      그 아바타가 리로드되면 새 저장소가 생기므로 다시 불러야 한다 · 읽는 쪽이 `pairs` 도중 주인 함수를 불러 주인이 키를 지우면 `next` 가 오류를 낼 수 있다(스냅샷엔 없던 일).
      원본 메타테이블은 옛 사본처럼 안 본다(raw) · `table.insert(t, nil)` 이 이제 오류(옛 클래스는 조용히 넘어감).
    - 다른 `ReadOnlyLuaTable` 사용처(Config · 어깨 NBT · Http · BlockState · ItemStack · LuaUtils · 문자열 메타테이블)는 그대로.
    - 공개 API 시그니처 변화 없음(클래스 추가뿐) → 애드온 재빌드 불필요.
    - 확인: `:fabric:build` 성공(JDK 21 · 믹스인 경고는 기존 2개뿐) · LuaJ 3.0.8-figura 소스로 재정의 대상을 확정(모드에 묶인 jar 와 클래스 동일) ·
      오프라인 시험 72/72(Lua 53 · Java 19 — pairs · ipairs · next · # · 중첩 · rawget · concat · unpack · 쓰기 13종 오류 · 살아 있는 반영 ·
      동일성 · 순환 · 키 하나 읽기 비용 · 캐시 누수 없음) — 시험 원본은 하네스 세션 스크래치(`viewtest/`)였다
    - 산출물 `figura-0.1.6-but-ai-edited.1+1.21.8-fabric-mc.jar` md5 `bc97e650…`
18. **`server_data` — 서버 플러그인 FiguraController 가 주인인 상태 · 신호를 코어 저장소로** (2026-10-10, 하네스 `projects/figura_controller` T2 · T4 · T8 배포 · ✅ 인게임 확인 — 19 를 고친 뒤 혼자 1 ~ 7(처음 모습 · set · 래그돌 · 히트박스 · 투명 · `/rc` · Flashback 되감기) · 여럿이 보는 것은 아직):
    - 규약 `figuracontroller:v1` — FSB `CustomFSBPacket`(`figura:ping/server`)의 `id` = `"figuracontroller:v1".hashCode()` · 몸 = 이진 op 줄.
      코덱 `common/src/main/java/kr/asmbl/figuracontroller/protocol/` 은 **플러그인 저장소(`plugins/FiguraController`)가 원본 · 여기는 그대로 사본** — 고치지 마라(하네스 `verify_codec.py` 가 대조)
    - `serverdata/ServerDataModel`(순수 — 패킷 적용 · «처음 건드리기 전» 기록 · 꺼내기 · Flashback 스냅샷) · `serverdata/ServerDataStore`(Minecraft 연결 — 가로채기 · 이벤트 나누기 · HELLO · 신호 보내기) · `serverdata/JsonLua`
    - `S2CCustomFSBPacketHandler` — 우리 id 면 **아바타보다 먼저** 저장소로(아바타 `server_packets` 에는 안 간다)
    - Lua `server_data`(`lua/api/ServerDataAPI` · `FiguraAPIManager` · 문서 `en_us.json` · `FiguraDocsManager` · `FiguraGlobalsDocs`):
      `get(name)` · `get(entity|uuid, name)` — «자기 값 없으면 전역» · `getGlobal` · `getAll([entity|uuid])`(읽기 전용 · 부를 때마다 새 표) · `watch` · `unwatch` ·
      `send(name, data)`(호스트 플레이어 아바타만) · 이벤트 `STATE_CHANGED(name, new, old, subject, initial)` · `SIGNAL(name, data, subject)`
    - 이벤트는 패킷마다가 아니라 **다음 클라 틱 시작**(`AvatarManager.tickLoadedAvatars` 맨 앞 → `Avatar.queueLuaCall` — 핑과 같은 대기열 · 틱 예산)에 «처음 ↔ 지금» 비교 —
      RESET 뒤 FULL(초기화 · 되감기)은 헛변화가 없다 · 같은 값이면 안 낸다(바이트 비교 — 1 ≠ 1.0) · 아바타가 실리면(`ENTITY_INIT` 직후) 지금 값을 `initial = true` 로 한 번
    - HELLO — `FSB.handleHandshake`(처음 · 다시 악수) · 비우기 — `FSB.onDisconnect` · `MinecraftMixin.clearLevel`(월드 · 리플레이 나감)
    - Flashback — `mixin/compat/FlashbackRecorderMixin`(`@Pseudo` · `writeCustomSnapshot` HEAD)이 녹화 스냅샷에 RESET · 이름 사전 · 전역/대상 FULL 을 넣는다
      (하네스 T1 스파이크 실측: 스냅샷 커스텀 페이로드는 되감기마다 돌아온다 · Render thread)
    - `AvatarManager.getLoadedCEMAvatars()` 추가 · 공개 API 는 추가뿐 → 애드온 재빌드 불필요
    - 확인: `:fabric:build` 성공 · 하네스 `verify_core_serverdata.py` — 순수 모델 29 + **서버 플러그인 → 패킷 → 이 모델 무작위 이어 붙이기**(씨앗 20 · 대조 96만 · 실패 0 —
      그 시험이 플러그인의 «같은 틱 보기 시작 → 끝» 결함을 찾았다) · ⚠ 아바타에 나누는 규칙 · Lua API 는 인게임(T8)
    - 서버 플러그인이 없는 서버: HELLO 는 FSB 가 리스너 없이 버린다 · 우리 id 패킷이 안 오니 아무 일도 없다(안전)
19. **`server_data.STATE_CHANGED` · `SIGNAL` 이 Lua 에서 nil 이던 것** (2026-10-10, 하네스 `projects/figura_controller` T8 인게임 첫 실측 · `d98e5a2` · ✅ 인게임 확인 — 배포 md5 `81ff87ee…`):
    - 원인: `LuaTypeManager` 는 화이트리스트 **메서드만** 메타테이블에 싣는다 — `@LuaWhitelist` **필드**는 그 클래스가 `__index` 를 가져야 보인다
      (`events` · `host` · `renderer` · `nameplate` … 코어의 필드 있는 19 클래스가 전부 그렇게 한다). 18 의 `ServerDataAPI` 만 `__index` 가 없었다
    - 고침: `ServerDataAPI.__index(key)`(대소문자 무시 — `events` 와 같다) · `__newindex`(대입하면 처리기 — `function server_data.STATE_CHANGED(...)`) · 문서 `server_data.__index.comment1`
    - ★ 18 의 확인은 Java 모델뿐이었다 — 하네스 `verify_core_serverdata.py` 에 ③ «Lua 표면»(코어 전체 정적 — 필드 있는 클래스는 `__index` 필수) · 자가 점검으로 이 결함을 되살리면 잡는다

20. **버전 이름 `0.1.6.4` · 옷장 업로드 · 삭제 메뉴 두 갈래** (2026-10-23, 하네스 `projects/mc_repositories` M41 · ⚠ 인게임 확인 전):
    - 버전 — 꼬리 `-but-ai-edited.N` → 넷째 자리(`0.1.6.4`). `utils/Version.java` 가 넷째 자리 `fork` 를 **있을 때만** 읽고 · 비교하고 · 되돌린다
      (없으면 -1 — 업스트림 꼴 `0.1.5` 가 `0.1.5.0` 으로 바뀌지 않게). `FiguraMod.COMPARE_VERSION` 은 넷째 자리를 뗀다(`FORK_PRERELEASE` 없앰)
    - ⚠ 옛 포크 · 공식 클라는 `0.1.6.4` 를 «잘못된 버전» 으로 읽어 `compareTo` 가 0 — 아바타는 그대로 보인다
    - 옷장 업로드 · 삭제 — 버튼을 누르면 늘 메뉴가 뜨고 두 갈래(기본 클라우드 · FSB)뿐. FSB 연결이면 기본이, 아니면(싱글 · 리플레이 · FSB 없는 서버) FSB 가 회색
      (`WardrobeScreen.refreshDestinations` · 안내 문구 `gui.wardrobe.main_cloud_off` · `server_cloud_off`). «둘 다» 항목은 뺐다 —
      `Destination.BOTH` 는 SillyPlugin `/figura upload both` 가 써서 남긴다
      ⚠ 26.4 가지는 기본 클라우드를 통째로 지웠다(아래 «26.4 가지» · `0.1.6.25`) — 메뉴 · `Destination` 이 없고 버튼이 바로 FSB 로 올린다
    - `ContextMenu.addAction` 이 만든 버튼을 돌려준다(항목 하나만 회색 · 안내 문구)
    - ✅ 인게임 확인(🙋 «서버 접속시, 싱글접속시 각각 버튼 비활성화 잘 되네» · 누를 수 있는 항목 초록 글자) · 릴리스 `v0.1.6.4`

21. **남 세팅용 옷장 · 데이터 고정 · 아바타 로드 알림 · 같은 폴더 한 번만 컴파일** (2026-10-23, 하네스 `projects/mc_repositories` M42 · 짝 애드온 `mods/figura_flashback` · ✅ 인게임 확인 — 디버그 막대기 옷장(FSB 멀티 · 리플레이) · 리플레이 아바타 · 숨김 · 옛 리플레이 · 처음 적용 오류 고친 뒤 정상):
    - 다른 플레이어를 보고 팝업 키(26.4 `0.1.6.26` · M85 — 옛 디버그 막대기 우클릭 `startUseItem` HEAD 는 지움 · 팝업 메뉴는 진입만 끊음) → `NonhostWardrobeScreen`(탭 없음 · 대상 미리보기 · 아바타 목록 · 선택 해제 = 고정 풀기 · «서버에서 다시 불러오기» = 고정 풀기 또는 reloadAvatar) — `MinecraftMixin.handleKeybinds` ·
      상호작용 패킷 안 보냄 · 블록 · 공중 · 비플레이어는 바닐라. `AvatarList.Picker` 로 «고르면 할 일 · 고른 표시» 를 넘긴다(옷장은 `HOST` — 예전 그대로)
    - 고정: 경로 표 `PINNED_USERS`(그대로) + 데이터 표 `PINNED_DATA`(새) · `pinAvatarData` · `getPinSource` · 경로가 늘 이긴다(`loadLocalAvatarFor` 가 데이터 고정을 지운다) ·
      `fetchBackend` · `reloadAvatar` 가 데이터로도 되살린다 · `unpinAvatar` · `resetPinsAndLock` 은 둘 다 푼다
    - 로드 알림: `UserData.loadAvatar` 끝 → 대기열 → `tickLoadedAvatars` 첫머리(클라 스레드 · panic 이어도)에서 듣는 쪽 호출
    - `LocalAvatarLoader.compileAvatarFolder` — 폴더 지문(상대 경로 · 수정 시각 · 크기 · 순서 무관 합)이 같으면 사본 + `metadata.uuid` 만 바꿈 · 16개 넘으면 비움
    - ★ `ServerDataStore.flushEvents` — **ENTITY_INIT 전인 아바타는 STATE_CHANGED · SIGNAL 분배에서 뺀다**. 리플레이 시작 때 애드온이 엔티티보다 아바타를 먼저 입히면
      변경 이벤트가 엔티티 없이 먼저 돌아 템플릿 `nickName.lua:18`(엔티티 API) 오류로 아바타가 멈췄다(🙋 🎬 3 «처음 아바타가 바뀌기까지 고장» · 로그 실측). 지금 값은 ENTITY_INIT 때 `onAvatarInit` 이 다시 준다

22. **새 부모 타입 `FirstPerson` — 바닐라 1인칭 손 패스** (2026-10-24, 하네스 `projects/mc_repositories` M44 · 0.1.6.6 / 26.3 가지 0.1.6.5+26.3 · ✅ 인게임 확인 — 두 판 축 · 흔들림 · 벽 · BSL 그림자 · 안 보일 때 · 시야 · 반투명 · Lua 전환):
    - `ParentType.FirstPerson`(분리 부모 · 별칭 대문자만) · `PartFilterScheme.FIRST_PERSON` · `Avatar.firstPersonPartsRender` — 손 포즈에 `scale(-1, -1, 1)`
      (뿌리 행렬의 Z축 180° 를 되돌림 → 카메라 공간 +X 오른쪽 · +Y 위 · −Z 앞) · `partToWorldMatrix` 갱신은 끈다
    - 걸 자리: `ItemInHandRendererMixin` — 1.21.8 `renderHandsWithItems` 의 `mulPose` ordinal 1 AFTER / 26.3 `submitHandsWithItems` 의 `rotateDegrees` ordinal 1 AFTER
      (흔들림 셋이 다 곱해진 뒤 · 팔 호출은 조건부라 거기 걸지 않는다)
    - 26.3 만: 반투명 정렬 표시를 `RenderUtils.preparingNonOitPass` 로 넓혀 HUD 와 손 패스 `prepareFrame` 동안 켠다(`GameRendererMixin.figura$sortHandPass`)
    - ⚠ 옛 코어는 부모 이름을 모르면 `catch` 로 무시해 일반 몸 파츠로 둔다 — 콘텐츠는 보는 클라이언트 모두에 이 판이 깔린 뒤 쓴다
    - 한계: 손 패스에는 OIT 가 없다(바닐라와 같다) — 서로 파고든 반투명은 면 중심 정렬로 일부 면이 빠진다 · Iris 셰이더팩 손 경로는 반투명 뒤 반투명이 더 빠진다

23. **26.3 가지 — 1인칭 손 회차 OIT** (2026-10-24, 하네스 `projects/mc_repositories` M45 · 0.1.6.6+26.3 · ✅ 인게임 확인 — 파고든 반투명 · 색유리 · 화면 효과 · 손 아이템 · 후처리 · OpenGL · Vulkan · Iris · 성능 약 0.08 ms):
    - 바닐라 손 저장소(`handAndScreenSubmitNodeStorage`)는 늘 OIT 꺼짐 → 서로 파고든 반투명이 면 정렬로만 그려져 일부 면이 빠졌다
    - `model/rendering/HandOitRenderer` — `renderItemInHand` 머리에서 손 저장소 `setUseImprovedTransparency(true)`(OIT 설정 켬 · 셰이더팩 없음) · 끝에서 끔 ·
      바닐라 손 패스가 열리기 전에 «불투명 → OIT 세 단계 · 깊이 범위 컬링 → 합성» 을 Figura 패스로 · `renderAllFeatures` 는 비침 · 맨 위만 ·
      대상 다섯 장은 `GameRenderer.resourcePool`(프레임 사이 풀)에서 레벨과 같은 꼴로 빌리고 돌려준다 · 반투명이 없으면 아무것도 안 한다
    - ⚠ 화면 효과(`block_screen_effect` · `fire_screen_effect`)는 OIT 짝이 없다 — 같은 저장소의 다른 회차라 손 회차에만 켠다(켜 둔 채 넘기면 멈춘다)
    - ⚠ OIT 꼴 묶음은 반투명 단계가 모두 `oitTranslucent` 하나 — `executeTranslucent` 를 부르면 두 번 그린다(레벨도 안 부른다)

24. **26.3 가지 — Figura 자체 섞기 렌더 타입 OIT 짝** (2026-10-24, 하네스 `projects/mc_repositories` M46 · 0.1.6.7+26.3 · ✅ 인게임 확인 — 파고든 `BLURRY` · `CUTOUT_EMISSIVE_SOLID` · 월드 큐브와 손 색유리 · OIT 끔 · Iris · OpenGL · Vulkan):
    - OIT 를 켜면 `FiguraSubmitUtils` 가 OIT 짝 없는 섞기 렌더 타입을 solid 로 보내 섞는 순서를 잃었다
    - ⚠ 26.4.1 — 짝 없는 `nonOitBuilder` 는 OIT 단계에 `null` 을 돌려준다. `supportsOit` 가 그것을 «짝 있음» 으로 읽어 `SOLID` 아바타를 보면 튕겼다(`0.1.6.53` 에서 고침 · `SOLID` 도 짝 `solidColor(stage)` — 바닐라 `core/position_color` 가 OIT 단계를 안다). 섞는 새 렌더 타입은 `RenderSetup.builder(단계 → 파이프라인)` 으로 만든다
    - `FiguraRenderTypes` — `BLURRY` 에 `.setOitPipelines(RenderPipelines.OIT_ENTITY)`(바닐라 entity_translucent 와 같은 설정 · 흐린 샘플러만 다름) ·
      `CUTOUT_EMISSIVE_SOLID` 에 `.setOitPipelines(RenderPipelines.OIT_BEACON_BEAM)`(반투명 beacon_beam 과 같은 파이프라인)
    - ⚠ `TEXTURED_GLINT` 는 짝 없음(바닐라 GLINT 반짝임도 없다 · 더하기 섞기) — OIT 켬이면 불투명 단계라 반투명 바탕 위에서는 «깊이 같음» 으로 얹을 깊이가 없어 안 보였다 → 25 에서 풀림
    - 반짝임은 주 렌더 타입으로 두면 바탕이 없어 OIT 와 무관하게 안 보인다 — 보조 레이어 + 보조 텍스처로 시험한다

25. **26.3 가지 — 반짝임 렌더 타입 OIT 짝** (2026-10-26, 하네스 `projects/mc_repositories` M47 · 0.1.6.8+26.3 · ✅ 인게임 확인 — `GLINT` · `GLINT2` · `TEXTURED_GLINT` · 색유리 가림 · 파고든 배치 · 불투명 바탕 · OIT 끔 · BSL · OpenGL · Vulkan · 비용 측정 오차 안):
    - 반짝임 셋(`GLINT` · `GLINT2` · `TEXTURED_GLINT`)에 `FiguraRenderPipelines.GLINT_OIT` — 바닐라 `GLINT` 와 같은 묶음(GLOBALS · PROJECTION · DYNAMIC_TRANSFORMS · FOG · SAMPLER0) · 꼭짓점 `core/glint`(`POSITION_TEX`) · 정의 `OIT_ADDITIVE`(빛만 더하는 표면 — 바닐라 `OIT_ENERGY_SWIRL` 과 같은 꼴) · 깊이 · 섞기는 OIT 단계 조각 몫
    - 조각 셰이더 `assets/figura/shaders/core/glint_oit.fsh` — 바닐라 `glint.fsh` 색 · 안개 + `oit.glsl` · 누적은 `c * c`(`BlendFunction.GLINT` 세기)
    - ⚠ 알파 단계는 `min(0.99, a)` — 깊이 범위가 알파 0.99 초과(`OIT_FULLY_OPAQUE_ALPHA`)를 불투명으로 보고 그 뒤 OIT 면을 컬링 깊이로 잘라 낸다 · 반짝임 텍스처 알파 1 → 뒤 반투명이 통째로 사라졌다(바닐라 `entity.fsh` `OIT_ADDITIVE` 와 같은 상한)
    - `GLINT` 는 바닐라 `patternedShieldGlint()` 사본(`SHIELD_GLINT`) — 바닐라 렌더 타입에는 짝을 못 붙인다 · 바닐라 `GLOBALS_SNIPPET` 은 비공개라 `BindGroupLayouts.GLOBALS` 를 직접
    - OIT 켬에서 반짝임은 겹친 반투명 면마다 얹힌다(OIT 끔은 맨 앞 면만) · 바탕 없는 반짝임(주 렌더 타입)은 OIT 켬에서만 보인다 — README 알려진 문제
    - 26.x 바닐라는 아이템 · 엔티티 반짝임을 바탕 셰이더 안 `GLINT` 정의로 옮겼다(`item_translucent_glint` + `OIT_ITEM_GLINT`) — 따로 덧칠하는 `GLINT` 파이프라인은 방패 · 갑옷 장식만 남았다

26. **셰이더팩 반짝임 당김 걷어 냄** (2026-10-26, 하네스 `projects/mc_repositories` M48 · 0.1.6.7 · ✅ 인게임 확인 — BSL 에서 반짝임 3인칭 · 1인칭 그대로):
    - 이력 9 의 `frontLayerOf` · `frontLayerGlint` · `GLINT_FRONT` · `ENTITY_GLINT_FRONT` · `TEXTURED_GLINT_FRONT` 를 없앴다 — 1인칭 소품은 `FirstPerson` 부모 타입(22)이 손 패스에서 그려, 셰이더에서 월드 파츠를 앞으로 당길 일이 없다(🙋)
    - 반짝임은 바닐라 렌더 타입 그대로 · 셰이더팩 `gbuffers_armor_glint.vsh` 의 순위 읽기는 그 칸이 0 이라 무해하다
    - 1인칭 월드 렌더의 «아이템 피벗 자리 손 아이템»(포크 #1)은 남긴다 — 옛 소품 콘텐츠가 쓴다

27. **아이템 피벗 손 아이템 — 1인칭 월드 · `FirstPerson` · HUD** (2026-10-28, 하네스 `projects/mc_repositories` M49 · 0.1.6.8 / 26.3 가지 0.1.6.11+26.3 · ✅ 인게임 확인 — 두 판 세 곳 · 한 손 · 빈손 · 지도 · 방패 · 활 · 1.21.8 F5 · 26.3 F5 · 발광 · OIT · BSL 은 아직):
    - 피벗 큐는 그리는 패스마다 모이지만 꺼내는 곳은 3인칭 레이어뿐이었다 → 패스마다 **그 패스 바로 뒤에서** 꺼낸다(1인칭 월드 `LevelRendererMixinFabric` · 손 패스 `ItemInHandRendererMixin` 의 `FirstPerson` 파츠 뒤 · HUD `Avatar.hudRender` 뒤) — 큐는 꺼낼 때 통째로 비우므로 패스 순서대로 붙으면 섞이지 않는다
    - 1인칭 두 곳에서 그렸으면 `fpPivotItemLeft/Right` 를 켜 바닐라 1인칭 손 아이템을 끈다(끄기는 1인칭 월드 패스가 매 프레임 먼저) · HUD 피벗은 바닐라를 그대로 둔다
    - 자세는 3인칭 레이어와 같다(16 배 · X −90° · THIRD_PERSON 표시) · HUD 는 GUI 표시 · 아이템마다 조명(`usesBlockLight` → `ITEMS_3D` · 아니면 `ITEMS_FLAT`)
    - 1.21.8 은 손 패스에 몸 상태가 없어 손 스택으로 아이템 상태를 만든다(`renderPivotHandItem`) · 즉시 그리기라 HUD 아이템마다 `setupFor` → `endBatch` · ⚠ HUD 아이템은 깊이 검사를 켠 채 그린다(파츠는 끈 채)
    - 26.3 은 몸 상태 `ArmedEntityRenderState` 의 손 아이템을 쓴다(`submitPivotHandItem`) · HUD 는 `hudRender` 뒤 `renderAllFeatures` 한 번이라 `FiguraHudRenderer.renderPivotItems` 가 조명별로 한 번씩 더 그리고 `ITEMS_3D` 로 되돌린다

28. **HUD 파츠 층 `part:setHudLevel(대상)`** (2026-11-11, 하네스 `projects/mc_repositories` M60 · 설계 `design/HUD_GUI_층/plan.md` · 0.1.6.9 · 🎬 전):
    - 1.21.6+ 바닐라 GUI 는 «모으기(`Gui.render` · 화면) → `GuiRenderer.render` 에서 한꺼번에 그리기» 두 단계 · 숫자 z 가 없고 새 요소는 «겹치는 것의 맨 위 칸 + 1» 에 들어간다
      → 옛 HUD(곧장 그리기)는 z 와 상관없이 모든 GUI 밑이었다 · 이제 HUD 는 층마다 그림 속 그림(`gui/FiguraHudRenderer` · 화면 크기)으로 묶음 «끝 직후» 에 넣는다 — 하트 · 채팅 글 위가 보장된다
    - ⚠ 층마다 텍스처를 따로 둔다 — 바닐라 그림 속 그림은 렌더러 하나에 텍스처 하나라 한 프레임 두 층을 같은 텍스처에 그리면 앞 층을 덮어쓴다
    - 자리: `mixin/gui/GuiHudLevelMixin`(Gui.render · renderHotbarAndDecorations 호출 뒤) · `ScreenHudLevelMixin`(renderWithTooltip) · `ContainerScreenHudLevelMixin`(든 아이템 앞) · `ChatScreenHudLevelMixin`(채팅 글 뒤) · `GameRendererMixin`(토스트 앞 · GuiRenderer.render 앞 = TOP)
    - 채팅은 둘(🙋 인게임 — 열린 채팅이 `CHAT` 판 위로 나옴): 채팅 창이 열리면 `Gui.renderChat` 은 `isChatFocused` 로 건너뛰고 `ChatScreen.render` 가 채팅을 그린다
      → `CHAT` = 닫힌 채팅 · `CHAT_FOCUSED`(`SCREEN_BACKGROUND` 와 `SCREEN` 사이) = `ChatScreenHudLevelMixin`(채팅 글 직후) · 채팅 창이 아닌 화면은 배경 뒤에 같이 넣는다 · 채팅 글 툴팁은 `setTooltipForNextFrame` 이라 `TOOLTIP`
    - ★ 자리마다 «아직 못 넣은 더 낮은 층» 까지 넣는다(`gui/FiguraHudLayers.upTo`) — F1 · 관전 · 화면 없음 · `setRenderHUD(false)` 에도 파츠가 남는다
    - 렌더러: `AvatarRenderer.prepareHudLevels`(프레임마다 파츠 → 층 · 자손 층 비트) · `ImmediateAvatarRenderer.renderPart` 가 그 층을 안 쓰는 묶음은 Lua 파츠 함수 전에 통째로 건너뛴다 · 조상은 변환만
    - z 창: 파츠 z −10000 ~ +10000(옛 계산 −10000 ~ 0 을 품음 · 26.3 은 ±1000 — 이식 때 맞춘다)
    - ⚠ 26.3 가지는 아직 옛 꼴(HUD 그림 하나를 맨 앞에) — 바닐라 이름이 바뀌어(`Hud.extractRenderState` · `extract…`) 자리를 다시 찾는다

29. **몸이 내려가 있던 동안 바뀐 서버 상태 — 쥐었다가 돌아오면 한 번** (2026-12-09, 하네스 `projects/별의별난연구소_3화` BM841 · `projects/mc_repositories` M78 · 0.1.6.12+26.3 · 🎬 전):
    - main 0.1.6.18 과 같은 고침 — `serverdata/HeldChanges.java`(새) · `ServerDataStore.java` 는 main 과 **같은 바이트**다(옮기기 전 두 가지의 `ServerDataModel` · `ServerDataStore` 도 같은 바이트였다)
    - 26.3 의 `Avatar.tick` «fetch this avatar entity» · `FiguraLuaRuntime.getUser` · `EntityAPI.checkEntity` 도 main 과 같은 꼴 — 몸이 돌아와도 `ENTITY_INIT` 은 다시 안 돈다
    - 자세한 까닭 · 동작 · 시험은 main 의 이력 34 · README 27

30. **26.4 가지 첫 판 — 26.3 가지를 26.4 로** (2026-12-10, 하네스 `projects/mc_repositories` M79 T3 · T4 · 0.1.6.13+26.4):
    - 가지 `26.4` 는 `26.3` 끝에서 따고 NoFigura `26.3` 을 `ce0017d2` 까지 합쳤다(`79f26281` · 그쪽 Vulkan 렌더 이전 포함 · 작성자 표시는 되돌림)
    - 26.4 API 로 옮김(`d80fe7cc` · `1750e242` · `b27e1636` · `6f0f953a` · `be3efc86`): 렌더 타입 `RenderSetup.builder(stage -> …)` · 파이프라인 매개변수 함수 ·
      `FiguraTexture` 는 `TextureHandle` 직접 구현 + `ExternalTextureProvider` · 손 OIT 는 바닐라 `executeOit` 꼴 · GUI 는 `extractRenderState(graphics)` 한 인자 ·
      열린 화면은 `minecraft.gui.screen()` · F3 항목은 레지스트리 · 탭 목록 머리 그림은 `extractContents`
    - 버린 것: 엔티티 통계 자세한 글(26.4 에 없음 — `E: 개수`) · `UIHelper.renderWithoutScissors` 의 가위 끄기(26.4 에 API 없음) · NoFigura `orderEmissiveLast` · 패스 개편(26.4 OIT 하위 패스와 겹침)

31. **main 렌더 없는 기능 다섯** (2026-12-10, 하네스 `projects/mc_repositories` M79 T7 · 0.1.6.14+26.4): main 커밋을 `cherry-pick -n` 으로 —
    가벼운 디버그 라이브러리(main 이력 · README 21) · 열린 화면 제목(22) · `physics`(25) · CEM 이름 조건 · 이름마다 아바타(12) ·
    26.4 맞춤은 `ResourceLocation` → `Identifier`(`FiguraIdentifier.of`) · `minecraft.gui.screen()` 뿐

32. **글 폭 · 높이 · 1인칭 화면 위치 · 엔티티 발광에서 파츠 빼기** (2026-12-10, 하네스 `projects/mc_repositories` M79 T8 · 0.1.6.15+26.4):
    - 글 폭 · 높이(20)는 그대로 · 1인칭 화면 위치(24)는 26.4 손 패스 투영이 `GameRenderer.hudProjection` 이라 같은 fov · 크기로 따로 만든 행렬로 잰다(`GameRendererAccessor`)
    - `setGlow(false)`(23)는 1.21.8 의 바깥선 버퍼 감싸기를 옮기지 않고 26.x 발광(바깥선 단계에 다시 제출) 위에서 `ImmediateFiguraRenderer.glowColorOf` 가 0 을 준다 —
      `false` 를 물려받은 자식도 같다 · 설계 하네스 `design/26.4_H_엔티티발광_파츠빼기/brief.md`

33. **HUD 파츠 층 `part:setHudLevel(대상)` — 26.4 차례** (2026-12-11, 하네스 `projects/mc_repositories` M79 T9 I · 0.1.6.16+26.4 · 설계 `design/26.4_I_HUD파츠층/brief.md`):
    - 방식은 1.21.8(28)과 같다 — 층마다 화면 크기 그림 속 그림을 그 묶음을 모은 직후에 넣는다(26.4 `GuiRenderState.findAppropriateNode` 겹침 규칙이 같다)
    - 차례는 26.4 GUI 모으기 차례: 핫바 묶음 안 하트 → 경험치 → 핫바 → 아이템 이름 · F3 은 화면 · 토스트 뒤(`DEBUG`) · 자막은 맨 끝 · 층 이름은 main 과 같다 · z 창 ±10000
    - 자리: `mixin/gui/HudHudLevelMixin`(`Hud.extractRenderState` · `extractHotbarAndDecorations` 호출 뒤) · `ScreenHudLevelMixin` · `ContainerScreenHudLevelMixin` ·
      `ChatScreenHudLevelMixin` · `GuiHudLevelMixin`(저장 표시 앞 · 디버그 뒤 · 자막 뒤) · `GameRendererMixin`(`GuiRenderer.render()` 앞 `TOP` · 프레임 닫기) · 넣기는 `gui/FiguraHudLayers`

34. **셰이더 켬 엔드 포탈 · 숨은 손 아이템 피벗 스위치** (2026-12-11, 하네스 `projects/mc_repositories` M79 T9 J · 0.1.6.16+26.4 · 설계 `design/26.4_J_셰이더켬엔드포탈/brief.md`):
    - main 0.1.6.17 과 같은 방식 — Iris `1.12.4+mc26.4` 에 내부 멤버 다섯이 다 있다 · 블록 엔티티 ID 는 정점을 쓰는 순간 실린다(백엔드 무관)
    - 26.4 는 그릴 때 정점을 써서 ID 를 켜는 자리가 `FiguraFeatureRenderer.drawBuffered` 다 · 바탕 파이프라인 `RenderPipelines.endPortal(EndPortalParameters(false, false))`

35. **VanillaHUD 가 다시 그리는 요소 위에 HUD 파츠 층** (2026-12-11, 하네스 `projects/mc_repositories` M79 K · 0.1.6.17+26.4 · 설계 `design/26.4_K_VanillaHUD층/brief.md`):
    - VanillaHUD(Polyfrost)는 가로챈 요소의 바닐라 그리기를 취소하고 기록만 한다 → OneConfig 가 `Hud.extractRenderState` 뒤 `OneConfig.submitHud` 에서 Compose 녹화를 한 번에 재생해 그린다
      → 바닐라 자리에 넣은 층은 그 요소 밑에 깔렸다
    - `mixin/compat/VanillaHudCaptureMixin`(`HudCapture.begin` HEAD · 요소 클래스 단순 이름 → 층)이 그 층을 미루고 `OneConfigSubmitHudMixin`(`submitHud` 모든 RETURN)이 넣는다 ·
      둘 다 `@Pseudo` · `require = 0` · 못 걸리면 미룬 층은 `TOOLTIP` 자리부터 함께 들어간다(`FiguraHudLayers.upTo`)
    - ⚠ 요소별 «그린 직후» 자리는 없다 — 미룬 층은 VanillaHUD 요소 전체 위이고, VanillaHUD 가 안 건드리는 채팅 글보다도 위다

## 1.21.8 API 어댑트 포인트 (이식/수정 시 주의)

- NBT: 1.21.5+에서 getter가 Optional 반환 → `getXxxOr(key, default)` / `.get()` 패턴
- `ResourceLocation` 생성자 제거 → `ResourceLocation.fromNamespaceAndPath(...)`
- `Minecraft.disconnect()`(무인자) 제거 → 믹스인은 공통 진입점 `disconnect(Lnet/minecraft/client/gui/screens/Screen;Z)V` 사용
- 믹스인 타겟 검증: loom 캐시 매핑 `~/.gradle/caches/fabric-loom/1.21.8/loom.mappings.../mappings.tiny`에서
  named 메서드 존재를 grep으로 사전 확인 가능

## 리플레이(Flashback) 동작 요약

- Flashback은 **수신 S2C 패킷만** 녹화 → FSB 서버패킷/핑은 기록됨, 로컬 실행(비-sync 본인 핑)은 기록 안 됨
- 재생 시 Flashback이 커스텀 페이로드를 복원·재디스패치 → R1 가드 완화로 아바타에 전달됨
- seek(타임라인 점프)는 5분 청크 스냅샷부터 재처리 — 아바타 커스텀 상태는 스냅샷에 없으므로
  **서버가 저주기(2초) 전체 상태 재전송**으로 복원 (서버측 fc 시스템 담당)
- 리플레이에서 타 플레이어 아바타는 메인 클라우드 업로드 + "모두 다시 불러오기" 필요 — **또는** `/figura nonhost_load <p> <path>`
  (클라 한정 pin, 리플레이를 나갈 때까지 유지) · `/figura netlock on` (클라우드/FSB 로딩 전면 정지). 위 10 참고.

## 이 포크에 의존하는 애드온 모드

`.libs/figura-0.1.6+1.21.8-fabric-mc.jar` 로 **이 프로젝트의 빌드 산출물을 사본 참조**한다.
**공개 API가 바뀌는 수정을 했으면 각 애드온의 `.libs/` 에 재복사 + 재빌드** 할 것
(UI 상수 등 내부 변경만이면 불필요).

- `../figura_sillyplugin_internal` — `silly` Lua API 애드온 (자체 확장 포함, CLAUDE.md 참고)
- `../figura_chatheads_internal` — 채팅 머리를 아바타 얼굴로 (CLAUDE.md 참고)
- `figura-aero-addon-main` — 포팅 불가 상태 (2026-09-25 옮길 때 옛 폴더에 이미 없었다 — 옮기지 않음)

또한 애드온이 **Figura 내부 클래스를 미신 타깃으로 삼는다**. 포크 코드를 리팩터링할 때
`FiguraLuaPrinter.lambda$static$*`, `LuaSound.lambda$play$*` 같은 합성 람다 이름이 밀리면
애드온이 조용히 깨지므로, 그런 변경 후엔 애드온도 함께 검증한다.

## 관련 문서

- FSB 플러그인/프로토콜/타 플러그인 API: `../figura_fsbplugin_internal/API.md`, `../figura_fsbplugin_internal/CLAUDE.md`
- 서버 CH↔아바타 브리지 규약: mc_content_production 하네스
  `knowledge/shared/fsb_bridge_system.md`
- 아바타 Lua docs(VSC 자동완성): 아바타 레포 `RaD_FiguraAvatars/.vscode/docs/`
  (server_packets/FSB 추가분 포함, 0.1.6 기준 전수 감사 완료)

## 26.3 가지 (하네스 M43 · 2026-12-11 지원 끝 — 가지를 지웠고 26.4 가 이어받았다 · 아래 렌더 규칙은 26.4 도 따른다)

- Minecraft 26.3 용 시험 가지 `26.3` 은 **별도 작업 폴더** `../figura_core_internal_26.3`(git worktree)에 있다 — main(1.21.8) 폴더 · 배포 · 촬영과 따로 논다
- 바탕은 NoFigura(원격 `nofigura` · Stranik2504/NoFigura) `26.3` 가지 위에 이 포크의 변경을 얹은 것 · 렌더는 NoFigura 쪽이고 우리 렌더 기능 일부는 아직 안 옮겼다(README «26.3 가지»)
- 빌드: **JDK 25**(`C:\Program Files\Java\jdk-25.0.4.1+1`) · `./gradlew :fabric:build` → `fabric/build/libs/figura-0.1.6.11+26.3-fabric-mc.jar` · 판 꼬리에 git 해시를 붙이지 않는다(`0.1.6.50` 부터 · 아래 26.4.1 절)
- 배포 `projects/mc_repositories/tools/deploy_263.py`(26.3 프로필 · 시험 서버 — 게임 · 서버가 켜져 있으면 안 쓴다) · 푸시 `repos.py publish core_263` · 릴리스 `repos.py release core_263`(태그 `v<버전>+26.3` · «Latest» 아님)
- README 는 main · `26.3` · `26.4` 세 가지에 **같은 바이트**로 둔다— 한 가지에서 README 를 고치면 나머지 둘에도 복사한다
- 26.x 렌더 규칙: OpenGL 직접 호출을 새로 쓰지 않는다 · 자체 기하는 렌더 타입별로 단계를 나눠 제출한다(OIT 를 켜면 반투명 단계가 하나로 묶인다 — `FiguraSubmitUtils`) · 새 렌더 파이프라인은 `IrisCompat` 에 연결한다 · OIT 없는 저장소(HUD · 1인칭 손)의 반투명 정렬은 준비 동안 `RenderUtils.preparingNonOitPass` · 손 회차는 OIT 를 켜면 `HandOitRenderer`(23) · Figura 자체 섞기 렌더 타입은 `setOitPipelines` 로 바닐라 OIT 짝을 붙인다(24 — 짝이 없으면 OIT 켬에서 solid 로 간다) · 빛만 더하는 덧칠(반짝임)은 `OIT_ADDITIVE` 짝 + 알파 단계 `min(0.99, a)`(25) · 바닐라 `submitModel` · `submitItem` 은 발광이면 **같은 호출 안에서** outline 제출을 하나 더 만든다 — 제출에 콜백을 옮기는 믹스인은 호출 RETURN 에서 비운다(첫 제출에서 비우면 바깥선 사본이 자세 없이 그려진다) · `LivingEntityRenderer.submit` 은 `setupAnim` 을 레이어 블록(`shouldRenderLayers && !layers.isEmpty()`) 안에서만 부른다 — 거기 거는 주입은 블록이 건너뛰어질 때의 대체 길이 있어야 하고(`figura$figuraRendered`) 레이어를 끌 땐 `RenderLayer.submit` 호출마다 · 바깥선 색은 제출마다 정점 색이다 — 색을 덮는 감싸기 소비자의 이어 쓰기 메서드는 자기 자신을 돌려준다 · 피벗 큐는 그 패스 바로 뒤에서 꺼낸다(27)

## 26.4 가지 (시험 · 하네스 M79)

- Minecraft 26.4 용 시험 가지 `26.4` 는 **별도 작업 폴더** `../figura_core_internal_26.4`(git worktree)에 있다 — `26.3` 가지를 올린 것 · main · 26.3 폴더와 따로 논다
- 들어간 것: `26.3` 가지 전부 + main 0.1.6.18 까지 전부(위 이력 30 ~ 35 · README «26.4 가지») · 판 `0.1.6.21+26.4`
- **26.4 에만 있는 것 — 촬영용 구조 개편**(하네스 M79 · 설계 `projects/mc_repositories/design/Figura_촬영용_구조개편/plan.md` · 판 `0.1.6.18` ~ `0.1.6.21` · README «26.4 가지»)
  - 실측: `utils/PerfProbe.java`(꺼져 있으면 `start()` 가 0 — 재는 자리 값 없음) · `commands/PerfCommand.java`(`/figura perf [초]` · `size`) · 프로파일러 구간은 `FiguraMod` 의 `profilerOff()` 로 설정 `profiler_sections` 를 본다
  - 권한: `permissions/PermissionPack.MAX` 하나 · 권한 화면 · 목록 · 저장(`PermissionManager`)은 지웠다 · `Permissions` 열거형과 호출 자리의 `permissions.get(X)` 는 그대로(값만 MAX) — 새 기능에 권한 검사를 더하지 않는다
  - 반경 컬링: `EntityRendererMixin.shouldRender` · `FiguraRenderer.cullRadius()` · `hasWorldParts()` · `RendererAPI.cullRadius` · `cullOff` · 설정 `avatar_culling` — ⚠ 넘겨받은 `culler` 를 쓴다(Iris 그림자 패스가 그림자 시야를 넘긴다) · WORLD 파츠는 엔티티 제출 때 그려지므로 그 아바타는 빼면 안 된다
  - **공식 클라우드 연결 없음**(하네스 M82 · `0.1.6.25`) — 아바타 주고받기 · 핑은 FSB 로만. `backend2/` 에는 `FSB` 와 FSB 로 잇는 작은 `NetworkStuff` 만 남았다(이름은 업스트림 병합 때문에 그대로)
    - 업로드 · 삭제는 `NetworkStuff.uploadAvatar(Avatar)` · `deleteAvatar()` 가 **안에서** FSB 연결을 검사한다(버튼 · 명령 · 애드온 · 하네스 링크 어느 길이든) — 없으면 ERROR 토스트 `backend.upload_fsb_offline` · `delete_fsb_offline`
    - 남의 아바타는 FSB 해시로만 받는다(`AvatarSource.OFFICIAL` 없음) — FSB 없는 곳(싱글 · 리플레이 · FSB 없는 서버)에서는 남의 아바타가 안 보이고 핑은 자기 화면에서만 돈다
    - 함께 지운 것: 인증 · HTTP · 웹소켓(nv-websocket 의존 · `SNIHelperMixin` · keystore) · `/figura backend2` · `/figura badge` · 런타임 리소스 받기(`FiguraRuntimeResources` · `ReloadableResourceManagerMixin` · `assets_version` — 이모지 · 번역 없음) · 옷장 motd · 새 판 링크 · 설정 `server_ip` · `update_channel` · `connection_toasts` · `local_assets` · `redownload_assets`
    - `getVersionStatus` 는 코어 자기 판(`COMPARE_VERSION`)과만 견준다 · 옷장 Help 탭(`HelpScreen` · `DocsScreen`)도 지웠다 — 탭은 Wardrobe · Settings(디버그면 Profile · Browser 더)
    - ⚠ SillyPlugin(main 전용)은 `NetworkStuff.Destination` · `tickSubscriptions` 믹스인에 기댄다 — 26.4 로 옮기면 그 둘을 걷어 낸다
  - 파츠 컬링: `FiguraModelPart` 상자(`localBounds` · `worldBounds` · `boxInView`) · `isOccluded`(`compat/SodiumCompat` 리플렉션 + 레이 9개) · 자동 컬링은 `ImmediateFiguraRenderer.renderPart` 의 행렬 직후 · 손 아이템 피벗은 `FiguraRenderer.culledPivots`
  - **몸 조종 · 스킨 — SillyPlugin 쓰임 기능을 코어로**(하네스 M90 S2 · `0.1.6.27` · 설계 `projects/mc_repositories/design/아바타_26.4/plan.md` §2-1) — 이름은 SillyPlugin 그대로 · `silly` 전역 · `setVel` 별칭 · 치트 게이트(설정 `CHEATS` · MOTD 옵트아웃)는 없다.
    `HostAPI` 에 몸 조종(`setVelocity` · `setPos` · `setRot` · `setBindPressed`)과 몸 상태 값(`gravity` · `friction` · `frictionValue` · `mayFly` · `noclip` · `entityCollisions` · `swimAllowed` · `handBob` · `handSway`)을 두고 호스트 아님은 아무 일도 안 한다 ·
    믹스인 `mixin/host/`(Entity · LivingEntity · Player · LocalPlayer · Block · GameRenderer.bobView · FirstPersonHandsAndItemsRenderer)는 `utils/HostBody.host()` 로 «살아 있는 호스트 아바타» 의 값만 읽는다 — 엔티티 값(`setNoGravity` 등)을 바꾸지 않아 아바타가 내려가면 저절로 바닐라(날기만 `mayFlyWasForced` 로 한 번 내린다) ·
    자기 몸 표시(충돌 상자 `HostBody.BOX_SCALES` · 달리기 먼지 `NO_SPRINT_PARTICLES` · `setBodyRot`)는 보는 모든 클라에서 돌고 `Avatar.clean()` · 런타임 오류 때 `HostBody.release` · 몹(CEM)은 `user:setBoundingBoxScale`(`EntityAPI.wearer` — 그 아바타의 user 객체에서만) ·
    충돌 상자는 플레이어 · 몹 모두 `LivingEntity.getDimensions` RETURN 한 자리(SillyPlugin 은 둘로 갈랐다) · `client:getSkin` · `getSkinModel` 은 엔티티 → 탭 목록 → `services().profileResolver()` + `SkinManager.get`(비동기 · 처음엔 nil · 10초 뒤 다시)
  - **HUD 후처리 층 `renderer:setHudPostEffect` · `setHudPostUniform`**(하네스 M90 S6 · `0.1.6.28` · 설계 `projects/mc_repositories/design/아바타_26.4/plan.md` §2-2) — `gui/FiguraHudPostEffect` · 자리는 바닐라 메뉴 흐림 자리 한 곳:
    `GuiHudPostMixin`(`Gui.extractRenderState` 의 HUD 직후 새 층 + 흐림 표시) · `GuiRenderStateMixin`(화면의 `blurBeforeThisStratum` 은 «바닐라 흐림도» 표시만 · `reset`) · `GuiRendererMixin`(`draw` 의 `processBlurEffect` 를 감싸 우리 체인 → 바닐라 흐림 · 그 자리를 건너뛴 프레임은 `draw` RETURN) ·
    uniform 은 PostPass 블록 버퍼가 `USAGE_UNIFORM` 뿐이라 바꾼 블록만 우리 `MappableRingBuffer` 를 `process` 동안 `customUniforms` 에 끼웠다 되돌린다(이름은 JSON `name` 을 따로 읽는다) · 시험 효과 `figura:hud_test_wave`(jar `assets/figura/post_effect` · `shaders/post`)
    OneConfig(VanillaHUD)는 같은 자리(`Hud.extractRenderState` 직후)에서 HUD 요소를 다시 그린다 → `OneConfigSubmitHudMixin` 이 `submitHud` RETURN 에서 파츠 층을 넣은 뒤 흐림 자리를 한 층 뒤로 옮긴다(`afterOneConfigHud` · 우리가 연 자리일 때만 · `0.1.6.29`)
  - **옷장 다시 불러오기 버튼 둘**(하네스 M126 · `0.1.6.58`) — `ReloadCommand.reloadSelf · reloadAll` 을 명령 · 단축키 · 옷장이 같이 쓴다 · 한글 문구는 jar `lang/ko_kr.json`(리팩 번역에 없는 키만)
  - **옷장 화면 새로 짜기**(하네스 M127 · `0.1.6.59`) — 팀 창 테마 그림이 이제 모드 기본 `textures/` 다(리팩이 아니라 여기를 고친다) · 미리보기는 «바둑판 → 아바타 → 창틀(`avatar_window.png`)» 차례 · 창틀은 조각을 원래 픽셀로 그린다 · `UIHelper.blitSliced` 모서리는 정수 픽셀 · 폴더 줄은 깊이만큼 들어가고 가지 선이 붙는다
  - **화면 뒤 흐림 끄기 `renderer:setScreenBlur(false)`**(하네스 M116 · `0.1.6.51`) — `ScreenMixin` 이 `Screen.extractBlurredBackground` 를 막는다(바닐라 화면은 모두 이 한 곳으로 요청한다) · 내 아바타 값만 · 어두운 배경은 그대로 · 아바타가 내려가면 저절로 바닐라
  - **끊김 후크는 `Minecraft.disconnect(Screen, boolean, boolean)`**(하네스 M121 · `0.1.6.55`) — 메뉴 «연결 끊기» 가 이것을 바로 부르고 짧은 `disconnect(Screen, boolean)` 도 이리로 온다. 짧은 쪽에 걸면 FSB 가 «연결됨» 으로 남아 재접속 뒤 업로드가 버려진다
  - **손 아이템 피벗의 창 모션**(하네스 M120 · `0.1.6.54`) — `ItemInHandLayerMixin.figura$vanillaItemMotion` 이 바닐라가 아이템에만 거는 모션(찌르기 `SpearAnimations.thirdPersonAttackItem` · 겨누기 `ArmPose.animateUseItem`)을 피벗 행렬에도 건다 · 끄기 `renderer:setVanillaItemMotion(false)`
    ⚠ 바닐라 `submitArmWithItem` 에 아이템 모션이 더 생기면(판 올림) 여기에도 같은 줄을 더한다
  - **파티클 명단은 약한 참조**(하네스 M119 · `0.1.6.52` · 설계 `projects/mc_repositories/design/파티클_명단_누수/brief.md`) — `ParticleEngineMixin.particleMap` 이 `WeakHashMap` 이라 엔진이 놓은 파티클은 GC 때 저절로 빠진다 · ⚠ `HashMap` 으로 되돌리지 않는다
    ⚠ 바닐라 `ParticleGroup.tickParticles` 에 건 믹스인(`ParticleGroupMixin`)은 AsyncParticles 가 켜져 있으면 안 불린다(비동기를 꺼도 GPU 가속 묶음은 안 지난다) — 파티클이 죽는 때를 거기서 잡지 않는다
  - **다리 풀이 · 자세 섞기 `kinematics`**(하네스 M96 O11 · `0.1.6.42` ~ `0.1.6.44` · 설계 `projects/mc_repositories/design/다리계산_자바이식_26.4/plan.md`) — `newPose`(범용 · 두 Lua 표를 섞어 바뀐 칸만 쓴다) · `newLegs`(문어 전용)
    `solver/` 는 마인크래프트 · LuaJ 를 안 쓴다(`LegSolver` 는 legCrawl.lua 를 줄 단위로 옮긴 것 · 셈 차례 · `%` · `^` 까지 Lua 그대로) · `LegsLua` 가 Lua 표 ↔ 풀이기를 다리마다 들여와 풀고 내보낸다(상태 정본은 Lua 표)
    ⚠ legCrawl.lua 의 풀이를 고치면 `LegSolver` 도 같은 줄을 고치고 하네스 `tests/leg_java/anchored.py` · `free.py` 를 돌린다(차 0 이어야 한다) · 명령 수 `LegsAPI.SOLVE_COST` · `GROUND_COST` · `PoseAPI.POSE_COST`
  - **디스플레이 CEM(가구)**(하네스 M96 O12 · `0.1.6.45` · 설계 `projects/mc_repositories/design/가구_디스플레이CEM_26.4/plan.md`) — `Avatar.worldRender` 가 엔티티가 `Display` 면 `updateLight` 를 끄고(파츠가 `lightFallback` = 엔티티 빛을 물려받는다) `displayWorldCull` 을 켠다 · `ImmediateFiguraRenderer` 는 Lua 가 `setAutoCull` 을 안 부른(`autoCullSet`) WORLD 파츠를 자동 컬링
    시험 `projects/mc_repositories/tests/perf_ep3/`(`prop_scene.sh` · `prop_read.py` · `prop_swap.sh` · `prop_light.sh`)
  - **안 보이는 아바타 애니(F4)**(하네스 M96 O5 · `0.1.6.46` · 설계 `projects/mc_repositories/design/최적화_26.4/plan.md` 「O5 덧잼」) — `MinecraftMixin.preTick` 이 `Avatar.animFrame` 을 올리고 `applyAnimations` 는 지난 2 프레임 안 그려졌으면 `AnimationPlayer.advance` 만 · `ImmediateFiguraRenderer.commonRender` 첫머리 `avatar.markDrawn()` 이 미룬 보간을 한다 · `clearAnimations` 는 보간한 프레임만
  - **텍스처 위치 재사용(I2)**(하네스 M96 O5 · `0.1.6.47`) — `FiguraTexture` 위치는 `avatar_tex/<번호>` · 번호는 `FREE_SLOTS` 에서 꺼내고 `close()` 끝에서 돌려준다(텍스처 관리자에 등록된 채면 안 돌려준다) · 바닐라 `RenderTypes` memoize 표는 위치를 열쇠로 칸을 남기고 그릴 때마다 `TextureManager.getTexture(위치)` 로 찾는다 — 그래서 위치를 다시 쓰면 칸도 다시 쓴다
  - **원작 NoFigura 26.4 이식에서 들인 고침 셋**(하네스 M97 · `0.1.6.48` · 대조 `ce0017d2..nofigura/26.4` — 원격 `nofigura` 가지 `26.4`) — ① `PreparedRenderTypeMixin` 은 26.4 `PreparedRenderType` 둘째 칸 `Function<OitStage, RenderPipeline>` 을 감싼다(옛 꼴은 `require = 0` 으로 조용히 안 걸려 HUD 글 깊이 끄기 · HUD 발광 컬링 끄기가 안 돌았다) · ② `WorldRenderPipelines.variant` — 26.4 `CUTOUT_CULL` · `TRANSLUCENT_CULL` 은 PER_FACE 가 없어 풀브라이트는 EMISSIVE · NO_CARDINAL 이 다 있을 때만 바탕 그대로 · 빈 색 대상은 `withUnusedColorTargetState` · ③ GPU 텍스처 읽기 셋(`host:screenshot` · `TextureAPI` · `TextureCustomization` 아틀라스) — 먼저 등록 → 펜스 안에서 `!isClosed()` 일 때만 채우고 `update()` · 안 들인 것: `AtlasManagerAccessor`(우리는 `TextureAtlasUtils`) · 파이프라인 이름 번호 매기기(우리는 바탕 이름) · `PauseScreenMixin` · GeckoLib 믹스인 · 판 숫자
- 빌드: **JDK 25** · `./gradlew :fabric:build` → `fabric/build/libs/figura-<판>+26.4.1-fabric-mc.jar` · jar 안 판(`fabric.mod.json`)은 `<판>+26.4.1` 그대로 — `0.1.6.49` 까지는 `-<git 해시>` 가 붙어 모드 목록 · 옷장에 보였다(`0.1.6.50` 에서 `build.gradle` `jarVersion = version` · 하네스 M106)
- 배포 `projects/mc_repositories/tools/deploy_264.py`(26.4 프로필 · 시험 서버 · 하네스 링크 26.4 jar 도) · 푸시 `repos.py publish core_264` · 릴리스 `repos.py release core_264`(태그 `v<버전>+26.4` · «Latest» 아님 · 🎬 뒤)
- 26.x 렌더 규칙은 위 «26.3 가지» 절과 같다 · 26.4 GUI 는 «모으기(`extract…`) → `GuiRenderer.render`» · 믹스인 자리는 하네스 scratchpad 점검기(`mixin_audit` · `mixin_at`)로 26.3 기준선과 견준다
