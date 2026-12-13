package org.figuramc.figura.ducks;

// HUD 후처리 층 — GuiRenderState 에 «여기서 흐림» 표시를 새 층(stratum) 앞에 둔다(FiguraHudPostEffect)
public interface GuiRenderStateExtension {
    /** 새 층을 열고 그 층 앞을 흐림 자리로 정한다 · 이미 누가 정했으면 아무것도 안 하고 false */
    boolean figura$blurAtNewStratum();

    /** 흐림 자리를 지금 층 뒤로 옮긴다 — 그사이 넣은 칸은 흐림 앞(효과 밑)이 된다 */
    void figura$moveBlurToNewStratum();
}
