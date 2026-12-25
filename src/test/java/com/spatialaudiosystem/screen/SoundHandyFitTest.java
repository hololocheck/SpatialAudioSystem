package com.spatialaudiosystem.screen;

import static org.assertj.core.api.Assertions.assertThat;

import com.manta.api.screen.JsonLayoutScreen;
import com.spatialaudiosystem.client.SoundHandyLayoutState;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * All of the handy's panel shows in every window: it stands off the window's corner, is made smaller in a window too low for
 * it, and a place it was dragged to in a larger window is kept inside a smaller one - as the mini HUD's is.
 */
class SoundHandyFitTest {
    private boolean capture;

    @BeforeEach
    void atRest() {
        capture = JsonLayoutScreen.WIKI_CAPTURE_MODE;
        JsonLayoutScreen.WIKI_CAPTURE_MODE = true;   // no slide
    }

    @AfterEach
    void putBack() {
        JsonLayoutScreen.WIKI_CAPTURE_MODE = capture;
        SoundHandyLayoutState.reset();
        SoundHandyLayoutState.setLayoutAdjustMode(false);
    }

    private static SoundHandyScreen open(int width, int height) {
        SoundHandyScreen handy = new SoundHandyScreen(ItemStack.EMPTY);
        handy.width = width;
        handy.height = height;
        return handy;
    }

    /** Where the panel is drawn: {x, y, w, h}. The base asks for the anchor on every frame, before it draws. */
    private static int[] drawn(SoundHandyScreen handy) {
        int[] at = handy.dialogAnchor(SoundHandyScreen.PANEL_W, SoundHandyScreen.PANEL_H);
        return handy.panelTransform().toScreenRect(new int[] {at[0], at[1], SoundHandyScreen.PANEL_W, SoundHandyScreen.PANEL_H});
    }

    private static void inside(String what, int[] r, int free, int width, int height) {
        assertThat(r[0]).as("left edge of %s in %d x %d", what, width, height).isGreaterThanOrEqualTo(free);
        assertThat(r[1]).as("top edge of %s in %d x %d", what, width, height).isGreaterThanOrEqualTo(free);
        assertThat(r[0] + r[2]).as("right edge of %s in %d x %d", what, width, height).isLessThanOrEqualTo(width);
        assertThat(r[1] + r[3]).as("lower edge of %s in %d x %d", what, width, height).isLessThanOrEqualTo(height);
    }

    // 427 x 240 is the window the game opens with (854 x 480 at GUI scale 2) and 320 x 240 the least it lays a GUI out for;
    // up to 375 there is no room for the panel's 360 with the 12 free under it and 4 above it.
    private static final int[][] SMALL = {{427, 240}, {320, 240}, {640, 360}, {640, 364}, {640, 375}};

    @Test
    void noWindowCutsThePanel() {
        for (int[] window : SMALL) {
            inside("the panel", drawn(open(window[0], window[1])), 4, window[0], window[1]);
        }
    }

    @Test
    void aWindowWithRoomShowsThePanelAtItsOwnSize() {
        assertThat(drawn(open(640, 376))).containsExactly(640 - 12 - 220, 376 - 12 - 360, 220, 360);
        assertThat(drawn(open(960, 540))).containsExactly(960 - 12 - 220, 540 - 12 - 360, 220, 360);
    }

    @Test
    void aPlaceFromALargerWindowShowsInASmallerOne() {
        SoundHandyLayoutState.setPanelOffset(-(960 - 12 - 220), -(540 - 12 - 360));   // the upper left corner of 960 x 540
        SoundHandyLayoutState.setHudOffset(960 - 8 - SoundHandyHudRenderer.PANEL_W, 48);   // and the lower right one
        for (int[] window : SMALL) {
            inside("the panel", drawn(open(window[0], window[1])), 0, window[0], window[1]);
            inside("the HUD", new int[] {SoundHandyHudRenderer.restingX(window[0]), SoundHandyHudRenderer.restingY(window[1]),
                    SoundHandyHudRenderer.PANEL_W, SoundHandyHudRenderer.PANEL_H}, 0, window[0], window[1]);
        }
        assertThat(drawn(open(960, 540))).as("back in the larger window").containsExactly(0, 0, 220, 360);
        assertThat(SoundHandyHudRenderer.restingX(960)).isEqualTo(960 - SoundHandyHudRenderer.PANEL_W);
        assertThat(SoundHandyHudRenderer.restingY(540)).isEqualTo(540 - SoundHandyHudRenderer.PANEL_H);
    }

    @Test
    void thePanelIsTakenByItsHeaderWhereItIsSeen() {
        SoundHandyLayoutState.setLayoutAdjustMode(true);
        SoundHandyLayoutState.setPanelOffset(-728, -168);   // from a larger window: the upper left corner here
        SoundHandyScreen handy = open(427, 240);
        int[] seen = drawn(handy);
        double x = seen[0] + seen[2] / 2.0;
        double y = seen[1] + 3;
        assertThat(handy.mouseClicked(x, y, 0)).isTrue();
        handy.mouseDragged(x, y, 0, 0, 0);
        assertThat(drawn(handy)).as("taken, not moved").containsExactly(seen);
        handy.mouseDragged(x + 30, y + 3, 0, 30, 3);
        assertThat(drawn(handy)).as("moved with the pointer").containsExactly(seen[0] + 30, seen[1] + 3, seen[2], seen[3]);
        handy.mouseDragged(x - 4000, y - 4000, 0, 0, 0);
        assertThat(drawn(handy)).as("and never out of the window").containsExactly(0, 0, seen[2], seen[3]);
        assertThat(new int[] {SoundHandyLayoutState.panelOffsetX(), SoundHandyLayoutState.panelOffsetY()})
                .as("what is kept is where it was left").containsExactly(-(427 - 12 - seen[2]), -(240 - 12 - seen[3]));
    }

    @Test
    void theHudIsTakenWhereItIsSeen() {
        SoundHandyLayoutState.setLayoutAdjustMode(true);
        SoundHandyLayoutState.setHudOffset(4000, -4000);
        SoundHandyScreen handy = open(427, 240);
        drawn(handy);
        int x = SoundHandyHudRenderer.restingX(427);
        int y = SoundHandyHudRenderer.restingY(240);
        assertThat(handy.mouseClicked(x + 5, y + 5, 0)).isTrue();
        handy.mouseDragged(x + 5, y + 5, 0, 0, 0);
        assertThat(new int[] {SoundHandyHudRenderer.restingX(427), SoundHandyHudRenderer.restingY(240)}).containsExactly(x, y);
        handy.mouseDragged(x - 15, y + 25, 0, -20, 20);
        assertThat(new int[] {SoundHandyHudRenderer.restingX(427), SoundHandyHudRenderer.restingY(240)})
                .containsExactly(x - 20, y + 20);
        handy.mouseDragged(x + 4000, y - 4000, 0, 0, 0);
        assertThat(new int[] {8 + SoundHandyLayoutState.hudOffsetX(), 240 - 48 - SoundHandyHudRenderer.PANEL_H
                + SoundHandyLayoutState.hudOffsetY()}).as("what is kept is where it was left").containsExactly(x, y);
    }
}
