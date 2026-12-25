package com.spatialaudiosystem.screen;

import com.manta.api.controller.ScrollViewport;
import com.manta.api.controller.TextInputController;
import com.manta.api.controller.ToggleSwitchController;
import com.manta.api.hud.HudCoexistentScreen;
import com.manta.api.render.TextCaretRenderer;
import com.manta.api.screen.JsonLayoutEngine;
import com.manta.api.screen.JsonLayoutPlainScreen;
import com.manta.api.screen.JsonLayoutScreen;
import com.manta.api.screen.PageLayer;
import com.manta.api.screen.PanelTransform;
import com.manta.api.state.BoolSlot;
import com.manta.api.state.ColorSlot;
import com.manta.api.state.MantaState;
import com.manta.api.state.NumberSlot;
import com.manta.api.state.TextSlot;
import com.spatialaudiosystem.blockentity.PlaybackDeviceBlockEntity;
import com.spatialaudiosystem.client.HandyClient;
import com.spatialaudiosystem.client.HandyDeviceListClient;
import com.spatialaudiosystem.client.HandyPanelGeometry;
import com.spatialaudiosystem.client.SoundHandyLayoutState;
import com.spatialaudiosystem.handy.HandyActions;
import com.spatialaudiosystem.handy.HandyDeviceRow;
import com.spatialaudiosystem.handy.SoundDeviceRegistry;
import com.spatialaudiosystem.item.ModDataComponents;
import com.spatialaudiosystem.item.ModItems;
import com.spatialaudiosystem.item.SoundHandyItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * The sound handy's screen (spec §2.4, v2.0): a phone-sized panel anchored bottom-right, the
 * way TSU's transit terminal is, that slides up from the bottom edge when opened and back down
 * when closed. Two pages under the nav - the owner's devices as a list, and the handy's
 * settings - and a third that is not a tab: clicking a device in the list opens that device's
 * page (name, position, state, and the actions), with a back arrow to the list.
 *
 * <p>Nothing here is authoritative. The rows are the server-synced cache
 * ({@link HandyDeviceListClient}); the target and the HUD flag live on the handy as data
 * components, so the wheel, the mini HUD and this screen all read one value. A click echoes
 * the change on the client stack for immediate feedback and sends the action; the server's
 * stack sync then confirms or corrects it.
 */
public class SoundHandyScreen extends JsonLayoutPlainScreen implements HudCoexistentScreen {

    /** Every value on this screen's pages is pushed (MANTA_7_CONCEPT §4.2): a page asks it nothing. */
    @Override
    protected boolean pushOnly() {
        return true;
    }
    static final int PANEL_W = 220;
    static final int PANEL_H = 360;
    private static final int RIGHT_MARGIN = 12;
    private static final int BOTTOM_MARGIN = 12;
    /** What stays free above the panel in a window too low for it. */
    private static final int TOP_MARGIN = 4;
    /** The transit terminal's slide (220 ms, ease-out), so the two panels feel like one family. */
    private static final long SLIDE_NANOS = 220_000_000L;

    /** Rows the list shows at once; the layout's repeat height is this many strides. */
    static final int VISIBLE_ROWS = 10;
    private static final int LIST_Y = 30;
    private static final int ROW_STRIDE = 26;
    private static final int LIST_H = VISIBLE_ROWS * ROW_STRIDE;
    private static final int THUMB_H = 30;
    private static final int ROW_ICON_X = 10;
    private static final int ROW_ICON_DY = 4;

    /** The three pages. R4.20.3: an enum stays an enum -- do not flatten it back to an int. */
    private enum Page { LIST, DEVICE, SETTINGS }
    private static final int SELECTED_BG = 0x334FC3F7;
    private static final int SELECTED_BORDER = 0xFF4FC3F7;
    private static final int NAV_ACTIVE_BG = 0x2E4FC3F7;
    private static final int DOT_PLAYING = 0xFF66BB6A;
    private static final int DOT_NO_MEDIUM = 0xFFEF5350;
    private static final int DOT_UNLOADED = 0xFF444444;
    // The icon is resolved on first use by the HUD renderer: a static initializer calling a
    // registry holder is what broke mod loading on 2026-09-04 (see SoundHandyHudRenderer).

    /** The layout-adjust drag: nothing, the mini HUD, or the panel by its header. */
    private static final int DRAG_NONE = 0;
    private static final int DRAG_HUD = 1;
    private static final int DRAG_PANEL = 2;
    private static final int HEADER_H = 24;
    private static final int ADJUST_ACCENT = 0xFFFFD54F;

    /** The device page slides in from the left and back out; the list stays put. */
    private static final long DEV_SLIDE_NANOS = 220_000_000L;
    /**
     * The dialog frame's cyan border (Manta's {@code DialogFrame.DIALOG_BORDER_W}, which is not
     * on the API surface): the slide is clipped inside it, so the page appears out of the navy
     * area and never over the border.
     */
    private static final int FRAME_BORDER_W = 2;
    /** The frame's corner radius and border colour (Manta's {@code DialogFrame}: 10 px, #4fc3f7), for the redraw during the slide. */
    private static final int FRAME_RADIUS = 10;
    private static final int FRAME_BORDER_ARGB = 0xFF4FC3F7;
    /**
     * The handy screen that "open device" was pressed on: the device screen draws it behind
     * itself and hands the player back to it on close, so the handy is never "closed" by
     * opening a device (user's real-device note 2026-09-05). Claimed once by the device screen.
     */
    private static SoundHandyScreen behind;

    private final com.manta.api.controller.TabController<Page> pages =
            new com.manta.api.controller.TabController<>(
                    java.util.List.of(Page.LIST, Page.DEVICE, Page.SETTINGS), Page.LIST);
    /** Where a finished slide-out should land; null while nothing is pending. */
    private Page pendingPage;
    private long devSlideNano;
    private boolean devSlidingOut;
    private boolean listRequested;
    private int dragging = DRAG_NONE;
    private int dragFromX;
    private int dragFromY;
    // Bottom-right anchor, refreshed every frame through dialogAnchor (a resize moves it).
    private int px;
    private int py;
    // The slide: open = from below the bottom edge to resting; close = resting to below.
    private final long openedAtNano = System.nanoTime();
    private boolean closing;
    private long closingAtNano;

    private final ScrollViewport listScroll =
            new ScrollViewport(() -> rows().size(), VISIBLE_ROWS);
    private final TextInputController nameInput =
            new TextInputController(SoundDeviceRegistry.MAX_NAME_CODE_POINTS, "")
                    .onSubmit(this::submitName)
                    .onEscape(this::cancelName);
    private final ToggleSwitchController hudToggle = new ToggleSwitchController("hd-hud-track", "hd-hud-knob",
            () -> !handy().getOrDefault(ModDataComponents.HANDY_HUD_HIDDEN, false), this::setHudShown);
    private final ToggleSwitchController layoutToggle = new ToggleSwitchController("hd-layout-track", "hd-layout-knob",
            this::layoutAdjust, v -> {
                if (this.wikiHandy != null) this.wikiLayoutAdjust = v;
                else SoundHandyLayoutState.setLayoutAdjustMode(v);
            });

    // ===== Manta 7 push (Phase 4, 2026-09-23) =====
    // Every value of the page is WRITTEN here each frame before the engine draws (render and
    // renderBehind): the device page's slide moves on the clock and the name box follows every
    // key, so a frame is the cadence the pull had - an unchanged value costs nothing. The screen
    // overrides no getDynamic*. The boxes are pushed as OFFSETS from each node's own static value
    // (the pull answered default + delta; hd-dev-x moves nodes that sit at three different x), a
    // list row that the pull answered with its default is pushed "none" (clear), and the hint
    // toggle and the transitions are the base screen's (FrameworkState).
    private MantaState pushed;
    private TextSlot tRowName, tRowPos, tDevName, tDevPos, tDevStatus;
    private ColorSlot cRowBg, cRowBorder, cRowDot, cNavList, cNavSettings,
            cHudTrack, cHudKnob, cLayoutTrack, cLayoutKnob, cDevNameBorder;
    private NumberSlot nCount, nThumbY, nHudKnobX, nLayoutKnobX, nDevX;
    private BoolSlot bTabList, bTabDevice, bTabSettings, bScrollbar, bListEmpty;

    public SoundHandyScreen(ItemStack handy) {
        super(Component.translatable("gui.spatialaudiosystem.sound_handy.title"));
        // Always the list: the mini HUD already names the target, and opening straight onto its
        // page read as "the handy jumps somewhere" (user's real-device note 2026-09-05).
        this.pages.setCurrent(Page.LIST);
    }

    /**
     * The wiki's stand-in (改善1, 2026-10-07): a handy of its own, devices of its own and a layout flag of its own - the
     * screen otherwise reads the handy in the player's hand, the device list the server sent this client and the
     * client's layout state, and writes the first and the last. Null for a real screen.
     */
    private ItemStack wikiHandy = null;
    private java.util.List<HandyDeviceRow> wikiRows = null;
    private boolean wikiLayoutAdjust = false;

    /**
     * A handy screen for the wiki and BelugaAOS's UI sweep ({@code SasWikiLiveCapture}'s table): a fresh handy, and four
     * devices - one with a medium and a board, one with a medium, one without a medium and one not loaded, so each state
     * of the list's dot shows.
     */
    public static SoundHandyScreen wikiCreate() {
        SoundHandyScreen s = new SoundHandyScreen(new ItemStack(ModItems.SOUND_HANDY.get()));
        s.wikiHandy = new ItemStack(ModItems.SOUND_HANDY.get());
        net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> world = net.minecraft.world.level.Level.OVERWORLD;
        s.wikiRows = new java.util.ArrayList<>(java.util.List.of(
                new HandyDeviceRow(GlobalPos.of(world, new net.minecraft.core.BlockPos(120, 64, -45)), "1番線 発車メロディ",
                        true, false, true, true, "departure_melody.mp3", "mp3"),
                new HandyDeviceRow(GlobalPos.of(world, new net.minecraft.core.BlockPos(96, 65, -30)), "改札前 案内放送",
                        true, false, true, false, "announce_next.mp3", "mp3"),
                new HandyDeviceRow(GlobalPos.of(world, new net.minecraft.core.BlockPos(128, 64, -60)), "2番線 接近チャイム",
                        true, false, false, false, "", ""),
                new HandyDeviceRow(GlobalPos.of(world, new net.minecraft.core.BlockPos(420, 70, 210)), "車庫 構内放送",
                        false, false, true, false, "yard_notice.ogg", "ogg")));
        return s;
    }

    /**
     * Puts the screen on a page by name for the sweep, without the page transition: "list" (where it opens) or
     * "settings". The device page needs a selected device and is not offered. "list-long" is the sweep's alone
     * (SasWikiLiveCapture's sweep-only states): the list holding twice the devices it shows, so its scrollbar thumb is up
     * to be dragged.
     */
    public void wikiApplyState(String state) {
        if ("settings".equals(state)) {
            pages.setCurrent(Page.SETTINGS);
        }
        if ("list-long".equals(state) && wikiRows != null) {
            for (int i = wikiRows.size(); i < 2 * VISIBLE_ROWS; i++) {
                wikiRows.add(new HandyDeviceRow(GlobalPos.of(net.minecraft.world.level.Level.OVERWORLD,
                        new net.minecraft.core.BlockPos(100 + 4 * i, 64, -20)), (i + 1) + "番線 案内放送",
                        true, false, true, false, "announce_next.mp3", "mp3"));
            }
        }
    }

    @Override
    protected String layoutJson() {
        return SasLayouts.load("layouts/sound-handy.json");
    }

    @Override
    protected String wikiPageId() { return "tools/sound-handy"; }

    // ---- placement: bottom-right, phone-sized, slid in from below (the transit terminal's shape) ----

    @Override
    protected int[] dialogAnchor(int displayW, int displayH) {
        px = this.width - PANEL_W - RIGHT_MARGIN + offsetX(SoundHandyLayoutState.panelOffsetX());
        py = this.height - PANEL_H - BOTTOM_MARGIN + offsetY(SoundHandyLayoutState.panelOffsetY());
        return new int[] {px, py};
    }

    /** {@code offset} kept where all of the panel shows as it is drawn: it may come from a larger window. */
    private int offsetX(int offset) {
        int drawn = Math.round(PANEL_W * panelScale());
        return HandyPanelGeometry.clampOffset(offset, this.width - RIGHT_MARGIN - drawn, drawn, this.width);
    }

    private int offsetY(int offset) {
        int drawn = Math.round(PANEL_H * panelScale());
        return HandyPanelGeometry.clampOffset(offset, this.height - BOTTOM_MARGIN - drawn, drawn, this.height);
    }

    /**
     * The world stays visible behind the panel, as it does behind TSU's transit terminal: the
     * base already suppresses the blur and the transparent gradient, but vanilla's
     * {@code renderBackground} still dims an in-world screen, so it is skipped whole
     * (user's real-device note 2026-09-05).
     */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Nothing: this is a small corner panel, not a full-screen dialog.
    }

    /** A fixed 220x360 panel: no auto-scale, so px/py and the dialog origin stay 1:1. */
    @Override
    protected boolean autoScaleEnabled() { return false; }

    @Override
    protected void init() {
        super.init();   // parses the layout and places the dialog from dialogAnchor
        // The list is pushed on every change, but a fresh copy at open costs one packet and
        // covers a handy picked up before the client had the list (init re-runs on resize).
        if (!listRequested && wikiRows == null) {
            listRequested = true;
            HandyClient.action(HandyActions.REQUEST_LIST, 0, null);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        pushAll();
        // The device page enters and leaves through the panel's left edge: while it moves, the
        // nodes past that edge must not show outside the panel (user's real-device note
        // 2026-09-05). GuiGraphics' scissor is in GUI coordinates, not the pose's, so the
        // clip is the panel's on-screen rectangle, shifted by the open/close slide.
        boolean clip = devPageOffset() != 0f;
        if (clip) {
            // Inside the frame's cyan border, not the panel's outer edge: the page must come
            // out of the navy area itself (user's real-device note 2026-09-05, round 5).
            int[] r = screenRect();
            int dy = Math.round(slideOffsetY());
            int inset = Math.round(FRAME_BORDER_W * panelScale());
            g.enableScissor(r[0] + inset, r[1] + dy + inset, r[0] + r[2] - inset, r[1] + r[3] + dy - inset);
        }
        windowPose.set(g.pose().last().pose());
        super.render(g, mouseX, mouseY, partialTick);   // the base draws the panel under panelTransform()
        if (clip) {
            // The clip took the frame's own border with it (the engine paints the frame before
            // the nodes, so the border cannot be left out of the clip - real-device note
            // 2026-09-05, round 6). Draw the border again, unclipped.
            g.disableScissor();
            redrawFrameBorder(g);
        }
        settleDevPage();
        if (closing && closeProgress() >= 1f) finishClose();
    }

    /**
     * The frame's border, under the panel's own transform: the same stroke the frame uses (an inside
     * band), so it lands on the same pixels the base drew it on.
     */
    private void redrawFrameBorder(GuiGraphics g) {
        g.pose().pushPose();
        panelTransform().applyTo(g.pose());
        com.manta.api.draw.SmoothRenderer.strokeRoundedRect(g, px, py, PANEL_W, PANEL_H,
                FRAME_RADIUS, FRAME_BORDER_W, FRAME_BORDER_ARGB);
        g.pose().popPose();
    }

    /**
     * The open/close slide and the fit, about the bottom-right corner so the panel stays flush in it.
     * The base draws the panel under it, maps the pointer back through it and reports the hit map
     * through it; until 2026-09-30 this screen did the first two itself and the hit map knew neither.
     * Behind a device screen the panel is drawn at rest ({@link #renderBehind}).
     */
    @Override
    protected PanelTransform panelTransform() {
        return new PanelTransform(px + PANEL_W, py + PANEL_H, panelScale(), 0f, drawnBehind ? 0f : slideOffsetY());
    }

    /** True while {@link #renderBehind} draws: the panel at rest, whatever its own slide says. */
    private boolean drawnBehind;

    /** The window's own pose, as it is before the base puts {@link #panelTransform()} on it. */
    private final org.joml.Matrix4f windowPose = new org.joml.Matrix4f();

    /**
     * The panel's on-screen rectangle {@code {x, y, w, h}} at rest: the dialog origin, scaled
     * about the bottom-right pivot the way {@link #render} draws it. What the device screen
     * reports to JEI while this panel is drawn behind it, and what the slide clips to.
     */
    int[] screenRect() {
        return HandyPanelGeometry.screenRect(px, py, PANEL_W, PANEL_H, panelScale());
    }

    /**
     * The same frame, drawn by the device screen that was opened from this one: the panel at
     * rest, no slide, no hover. Input never reaches it while it is behind.
     */
    void renderBehind(GuiGraphics g, float partialTick) {
        pushAll();
        windowPose.set(g.pose().last().pose());
        drawnBehind = true;
        try {
            super.render(g, -1, -1, partialTick);   // the base draws it under panelTransform(), at rest
        } finally {
            drawnBehind = false;
        }
    }

    /**
     * Follows the GUI scale (R4.22.4), shrinking only when the panel would not fit between its two margins.
     *
     * <p>This used to multiply by {@code 2.0 / guiScale} -- the "always GUI scale 2"
     * normalisation the rules banned in v1.22. Identical at GUI scale 2; at other scales the
     * panel now follows the setting instead of cancelling it.
     */
    private float panelScale() {
        return com.manta.api.screen.PanelFit.scale(this.width, this.height, PANEL_W, PANEL_H, BOTTOM_MARGIN + TOP_MARGIN);
    }

    private float slideOffsetY() {
        if (JsonLayoutScreen.WIKI_CAPTURE_MODE) return 0f;   // the capture wants the resting frame
        float dist = this.height - getDialogScreenY();
        if (closing) return dist * easeOut(closeProgress());
        long elapsed = System.nanoTime() - openedAtNano;
        if (elapsed >= SLIDE_NANOS) return 0f;
        float t = elapsed / (float) SLIDE_NANOS;
        return dist * (1f - easeOut(t));
    }

    private float closeProgress() {
        if (!closing) return 0f;
        return Math.min(1f, (System.nanoTime() - closingAtNano) / (float) SLIDE_NANOS);
    }

    /** パネルのスライド。 二次 ease-out のまま (動きは変えず式だけ Manta の {@code Easing} へ)。 */
    private static float easeOut(float t) {
        return com.manta.api.anim.Easing.EASE_OUT.apply(t);
    }

    /** Close = slide down, then the real close; the base's scale+fade does not run (onClose is ours). */
    @Override
    public void onClose() {
        if (closing) return;
        closing = true;
        closingAtNano = System.nanoTime();
    }

    private void finishClose() {
        closing = false;
        super.performClose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // A click during either slide is swallowed (review 2026-09-04): the panel is moving under it.
        if (closing || slideOffsetY() != 0f) return true;
        // Same for the device page's own slide: a button in motion must not act (review 2026-09-05).
        if (devPageOffset() != 0f) return true;
        // The stand-in's layout flag moves nothing: the offsets it would drag are the client's own.
        if (wikiHandy == null && SoundHandyLayoutState.layoutAdjustMode() && button == 0 && beginDrag(mouseX, mouseY)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);   // the base maps the screen point itself
    }

    /** Grabs the mini HUD or the panel header, in raw screen coordinates. */
    private boolean beginDrag(double mouseX, double mouseY) {
        int hudX = SoundHandyHudRenderer.restingX(this.width);
        int hudY = SoundHandyHudRenderer.restingY(this.height);
        if (inRect(mouseX, mouseY, hudX, hudY, SoundHandyHudRenderer.PANEL_W, SoundHandyHudRenderer.PANEL_H)) {
            dragging = DRAG_HUD;
            dragFromX = (int) mouseX - SoundHandyHudRenderer.offsetX(SoundHandyLayoutState.hudOffsetX(), this.width);
            dragFromY = (int) mouseY - SoundHandyHudRenderer.offsetY(SoundHandyLayoutState.hudOffsetY(), this.height);
            return true;
        }
        PanelTransform panel = panelTransform();
        if (inRect(panel.toPanelX(mouseX), panel.toPanelY(mouseY), px, py, PANEL_W, HEADER_H)) {
            dragging = DRAG_PANEL;
            dragFromX = (int) mouseX - offsetX(SoundHandyLayoutState.panelOffsetX());
            dragFromY = (int) mouseY - offsetY(SoundHandyLayoutState.panelOffsetY());
            return true;
        }
        return false;
    }

    private static boolean inRect(double mx, double my, int x, int y, int w, int h) {
        return com.manta.api.hud.Rects.contains(mx, my, x, y, w, h);
    }

    /** The blinking caret over the name box while it is being edited (the shared component). */
    @Override
    public void drawCanvas(GuiGraphics g, String[] classes, String key,
                           int x, int y, int w, int h, int mouseX, int mouseY) {
        if ("hd-dev-name-caret".equals(key) && nameInput.isFocused()) {
            // The typed text, not display(): that one shows the placeholder while the box is
            // empty, and the caret would sit after the placeholder instead of at the start.
            TextCaretRenderer.draw(g, this.font, nameInput.value(), x, y, w, h, SELECTED_BORDER, nameInput);
        }
    }

    /**
     * The handy screen a device screen should draw behind itself and return to - but only when
     * that handy is {@code current}, the screen being replaced right now. A refused OPEN leaves
     * the handoff behind; without this check the next device opened from the world would adopt
     * it (review 2026-09-05). Claims it.
     */
    static SoundHandyScreen takeBehindIf(net.minecraft.client.gui.screens.Screen current) {
        SoundHandyScreen s = behind;
        if (s == null || s != current) return null;
        behind = null;
        return s;
    }

    /** Leaving for any other reason than a device screen taking over drops the handoff. */
    @Override
    public void removed() {
        super.removed();
        if (behind == this) behind = null;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragging != DRAG_NONE) {
            dragging = DRAG_NONE;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragging == DRAG_HUD) {
            int ox = (int) mouseX - dragFromX;
            int oy = (int) mouseY - dragFromY;
            // Clamped so neither panel can be dragged off the screen and become unreachable
            // (there would be no way to grab it again - review 2026-09-05).
            SoundHandyLayoutState.setHudOffset(SoundHandyHudRenderer.offsetX(ox, this.width),
                    SoundHandyHudRenderer.offsetY(oy, this.height));
            return true;
        }
        if (dragging == DRAG_PANEL) {
            int ox = (int) mouseX - dragFromX;
            int oy = (int) mouseY - dragFromY;
            SoundHandyLayoutState.setPanelOffset(offsetX(ox), offsetY(oy));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (closing) return true;
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** The playback device's own item icon at the head of each visible row (the layout has no item node). */
    @Override
    protected void afterDialogRender(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (pages.is(Page.LIST)) {
            int rows = listScroll.rowCount();
            for (int i = 0; i < rows; i++) {
                int x = dialogLocalToScreenX(ROW_ICON_X);
                int y = dialogLocalToScreenY(LIST_Y + i * ROW_STRIDE + ROW_ICON_DY);
                g.renderItem(SoundHandyHudRenderer.deviceIcon(), x, y);
            }
        }
        if (layoutAdjust()) renderLayoutAdjust(g);
    }

    /**
     * Layout-adjust mode: the mini HUD is drawn where it will actually appear, so it can be
     * dragged while this screen is open (the HUD itself never renders over a screen, R2.3.2).
     * The panel is dragged by its own header. Both are outlined so what will move is visible.
     */
    private void renderLayoutAdjust(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        // The mini HUD itself is drawn by its renderer under this screen (HudCoexistentScreen);
        // here only the frame that says "this one moves", at its resting place - in the window's
        // own pose, because the HUD is no part of the panel this method draws on.
        int hudX = SoundHandyHudRenderer.restingX(this.width);
        int hudY = SoundHandyHudRenderer.restingY(this.height);
        g.pose().pushPose();
        g.pose().last().pose().set(windowPose);
        outline(g, hudX - 1, hudY - 1, SoundHandyHudRenderer.PANEL_W + 2, SoundHandyHudRenderer.PANEL_H + 2);
        com.manta.api.text.MantaText.draw(g, mc.font, Component.translatable("gui.spatialaudiosystem.sound_handy.drag_hud").getString(), hudX, hudY - 11, ADJUST_ACCENT);
        g.pose().popPose();
        int headerX = dialogLocalToScreenX(0);
        int headerY = dialogLocalToScreenY(0);
        outline(g, headerX, headerY, dialogScaleAmount(PANEL_W), dialogScaleAmount(HEADER_H));
        com.manta.api.text.MantaText.draw(g, mc.font, Component.translatable("gui.spatialaudiosystem.sound_handy.drag_panel").getString(), headerX, headerY - 11, ADJUST_ACCENT);
    }

    /** 1px の角枠。 R4.2.2: 枠線だけを 4 本の fill で描かない (radius 0 なので見た目は同じ)。 */
    private static void outline(GuiGraphics g, int x, int y, int w, int h) {
        com.manta.api.draw.SmoothRenderer.strokeRoundedRect(g, x, y, w, h, 0f, 1f, ADJUST_ACCENT);
    }

    // ---- what the screen reads ------------------------------------------------------------

    /** The handy in the player's hand, or empty once it is put away (every action is then a no-op); the stand-in's own. */
    private ItemStack handy() {
        if (wikiHandy != null) return wikiHandy;
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null ? ItemStack.EMPTY : SoundHandyItem.held(mc.player);
    }

    /** The devices the server sent this client - or the stand-in's own. */
    private java.util.List<HandyDeviceRow> rows() {
        return wikiRows != null ? wikiRows : HandyDeviceListClient.rows();
    }

    private boolean layoutAdjust() {
        return wikiHandy != null ? wikiLayoutAdjust : SoundHandyLayoutState.layoutAdjustMode();
    }

    private GlobalPos selectedPos() {
        return handy().get(ModDataComponents.HANDY_SELECTED_DEVICE);
    }

    /** The selected device's index in {@link #rows()}, as {@code HandyDeviceListClient.selectedIndex} finds it. */
    private int selectedIndex() {
        GlobalPos pos = selectedPos();
        java.util.List<HandyDeviceRow> r = rows();
        for (int i = 0; pos != null && i < r.size(); i++) {
            if (r.get(i).pos().equals(pos)) return i;
        }
        return -1;
    }

    private HandyDeviceRow selectedRow() {
        int i = selectedIndex();
        return i < 0 ? null : rows().get(i);
    }

    /** The list index under the repeat row being resolved (window offset applied), or -1. */
    private int rowIndexAtRepeat() {
        int idx = JsonLayoutEngine.currentRepeatIndex();
        return idx < 0 ? -1 : idx + listScroll.offset();
    }

    private HandyDeviceRow rowAtRepeat() {
        int i = rowIndexAtRepeat();
        List<HandyDeviceRow> rows = rows();
        return i >= 0 && i < rows.size() ? rows.get(i) : null;
    }

    private static String nameText(HandyDeviceRow row) {
        return row.name().isEmpty()
                ? Component.translatable("gui.spatialaudiosystem.sound_handy.name_placeholder").getString()
                : row.name();
    }

    private static String posText(GlobalPos pos) {
        return pos.pos().getX() + ", " + pos.pos().getY() + ", " + pos.pos().getZ()
                + " · " + pos.dimension().location().getPath();
    }

    private static String statusText(HandyDeviceRow row) {
        if (!row.loaded()) return Component.translatable("gui.spatialaudiosystem.sound_handy.not_loaded").getString();
        if (row.playing()) return Component.translatable("gui.spatialaudiosystem.status_playing").getString();
        if (!row.hasMedium()) return Component.translatable("hud.spatialaudiosystem.handy_no_medium").getString();
        return Component.translatable("gui.spatialaudiosystem.status_stopped").getString();
    }

    /** The dot answers "can it play": green with a medium, red without (user's note 2026-09-05); dark when unloaded. */
    private static int dotColor(HandyDeviceRow row) {
        if (!row.loaded()) return DOT_UNLOADED;
        return row.hasMedium() ? DOT_PLAYING : DOT_NO_MEDIUM;
    }

    // ---- the push (Manta 7) ----------------------------------------------------------------

    @Override
    protected void pageOpened(Object page, PageLayer layer) {
        if (layer != PageLayer.PRIMARY) return;
        pushed = MantaState.of(page);
        tRowName = pushed.text("hd-row-name");
        tRowPos = pushed.text("hd-row-pos");
        tDevName = pushed.text("hd-dev-name-text");
        tDevPos = pushed.text("hd-dev-pos");
        tDevStatus = pushed.text("hd-dev-status");
        cRowBg = pushed.color("hd-row-bg");
        cRowBorder = pushed.color("hd-row-border");
        cRowDot = pushed.color("hd-row-dot");
        cNavList = pushed.color("hd-nav-list-bg");
        cNavSettings = pushed.color("hd-nav-settings-bg");
        cHudTrack = pushed.color("hd-hud-track-bg");
        cHudKnob = pushed.color("hd-hud-knob-bg");
        cLayoutTrack = pushed.color("hd-layout-track-bg");
        cLayoutKnob = pushed.color("hd-layout-knob-bg");
        cDevNameBorder = pushed.color("hd-dev-name-border");
        nCount = pushed.number("hd-count");
        nThumbY = pushed.number("hd-thumb-y");
        nHudKnobX = pushed.number("hd-hud-knob-x");
        nLayoutKnobX = pushed.number("hd-layout-knob-x");
        nDevX = pushed.number("hd-dev-x");
        bTabList = pushed.bool("hd-tab-list");
        bTabDevice = pushed.bool("hd-tab-device");
        bTabSettings = pushed.bool("hd-tab-settings");
        bScrollbar = pushed.bool("hd-scrollbar");
        bListEmpty = pushed.bool("hd-list-empty");
        // The pull answered every class-only node with its own default text: declining is the same.
        pushed.textByKeyOnly();
        // The row slots are the screen's from the first frame, rows or not: the list arrives by packet after
        // the page opens, and a player with no device never has a row - an unpushed slot would be asked of a
        // handler that answers nothing, every frame (measured 2026-09-23: `unassigned 5` on open). None is
        // what the pull answered outside a row; each row that exists is pushed below.
        pushed.clear(tRowName);
        pushed.clear(tRowPos);
        pushed.clear(cRowBg);
        pushed.clear(cRowBorder);
        pushed.clear(cRowDot);
        pushAll();
    }

    /** Every value of the page, from the expressions the pull answered with. An unchanged value costs nothing. */
    private void pushAll() {
        if (pushed == null || !pushed.isOpen()) return;
        HandyDeviceRow sel = selectedRow();
        pushed.set(tDevName, nameInput.isFocused() ? nameInput.display() : sel == null ? "" : nameText(sel));
        pushed.set(tDevPos, sel == null ? "" : posText(sel.pos()));
        pushed.set(tDevStatus, sel == null ? "" : statusText(sel));
        if (nameInput.isFocused()) {
            pushed.set(cDevNameBorder, SELECTED_BORDER);
        } else {
            pushed.clear(cDevNameBorder);   // the pull's defaultArgb: the box's own border
        }
        pushed.set(cNavList, !pages.is(Page.SETTINGS) ? NAV_ACTIVE_BG : 0);
        pushed.set(cNavSettings, pages.is(Page.SETTINGS) ? NAV_ACTIVE_BG : 0);
        pushed.set(cHudTrack, hudToggle.trackBg());
        pushed.set(cHudKnob, hudToggle.knobBg());
        pushed.set(cLayoutTrack, layoutToggle.trackBg());
        pushed.set(cLayoutKnob, layoutToggle.knobBg());
        // Offsets: each helper is default + delta, so its delta is its answer for 0.
        pushed.setOffset(nThumbY, listScroll.thumbY(0, LIST_H - 2, THUMB_H));
        pushed.setOffset(nHudKnobX, hudToggle.knobX(0));
        pushed.setOffset(nLayoutKnobX, layoutToggle.knobX(0));
        pushed.setOffset(nDevX, Math.round(devPageOffset()));
        pushed.set(bTabList, pages.is(Page.LIST));
        pushed.set(bTabDevice, pages.is(Page.DEVICE) && sel != null);
        pushed.set(bTabSettings, pages.is(Page.SETTINGS));
        pushed.set(bScrollbar, pages.is(Page.LIST) && listScroll.needsScrollbar());
        List<HandyDeviceRow> rows = rows();
        pushed.set(bListEmpty, rows.isEmpty());
        int count = pages.is(Page.LIST) ? listScroll.rowCount() : 0;
        pushed.set(nCount, count);
        int selected = selectedIndex();
        for (int r = 0; r < count; r++) {
            int i = r + listScroll.offset();   // the window's offset, as rowIndexAtRepeat applies it
            HandyDeviceRow row = i >= 0 && i < rows.size() ? rows.get(i) : null;
            pushed.set(tRowName, r, row == null ? "" : nameText(row));
            pushed.set(tRowPos, r, row == null ? "" : posText(row.pos()));
            if (i == selected) {
                pushed.set(cRowBg, r, SELECTED_BG);
                pushed.set(cRowBorder, r, SELECTED_BORDER);
            } else {
                pushed.clear(cRowBg, r);   // the pull's defaultArgb: the row's own colour
                pushed.clear(cRowBorder, r);
            }
            if (row == null) {
                pushed.clear(cRowDot, r);
            } else {
                pushed.set(cRowDot, r, dotColor(row));
            }
        }
    }

    @Override
    public boolean onElementWheel(String[] classes, String key, int mouseX, int mouseY, double scrollY) {
        if ("hd-list-scroll".equals(key)) {
            if (!pages.is(Page.LIST)) return false;
            listScroll.scroll(scrollY > 0 ? -1 : 1);
            return true;
        }
        return super.onElementWheel(classes, key, mouseX, mouseY, scrollY);
    }

    /** The list's thumb, grabbed and dragged (Manta 2.87.0's dragThumb, R4.19.5). */
    @Override
    public boolean onElementDrag(String[] classes, String key, int mouseX, int mouseY,
                                 int elementX, int elementY, int elementW, int elementH, boolean pressed) {
        if ("hd-thumb-drag".equals(key)) {
            return pages.is(Page.LIST) && listScroll.dragThumb(mouseY, pressed);
        }
        return super.onElementDrag(classes, key, mouseX, mouseY, elementX, elementY, elementW, elementH, pressed);
    }

    @Override
    protected void handleMainClick(String[] classes, int mouseX, int mouseY, int button) {
        if (devSlidingOut) return;   // the page the player just left must not act on the way out
        if (hudToggle.handleClick(classes)) return;
        if (layoutToggle.handleClick(classes)) return;
        for (String c : classes) {
            if ("hd-layout-reset".equals(c)) {
                if (wikiHandy == null) SoundHandyLayoutState.reset();
                return;
            }
            switch (c) {
                // The base closes an open overlay on this class and otherwise hands it here.
                case "mc-popup-close": onClose(); return;
                case "hd-row": {
                    HandyDeviceRow r = rowAtRepeat();
                    if (r != null) {
                        select(r.pos());
                        showPage(Page.DEVICE);
                    }
                    return;
                }
                case "hd-dev-back": showPage(Page.LIST); return;
                case "hd-nav-list": showPage(Page.LIST); return;
                case "hd-nav-settings": showPage(Page.SETTINGS); return;
                case "hd-dev-name-box": beginName(); return;
                case "hd-dev-play": sendAtSelected(HandyActions.PLAY); return;
                case "hd-dev-stop": sendAtSelected(HandyActions.STOP); return;
                case "hd-dev-test": sendAtSelected(HandyActions.TEST); return;
                case "hd-dev-test-stop":
                    if (!handy().isEmpty()) {
                        HandyClient.action(HandyActions.STOP_TEST, 0, null);
                    }
                    return;
                case "hd-dev-open": openRemote(); return;
                default:
                    break;
            }
        }
    }

    // ---- actions --------------------------------------------------------------------------

    private void showPage(Page next) {
        if (nameInput.isFocused()) cancelName();
        if (pages.is(next) && !devSlidingOut) return;
        if (next == Page.DEVICE) {
            // In from the left; the list underneath is hidden by the page's own visibility.
            pages.setCurrent(Page.DEVICE);
            pendingPage = null;
            devSlidingOut = false;
            devSlideNano = System.nanoTime();
        } else if (pages.is(Page.DEVICE)) {
            // Out to the left first; the switch happens when the slide has finished (render()).
            pendingPage = next;
            devSlidingOut = true;
            devSlideNano = System.nanoTime();
        } else {
            pages.setCurrent(next);
        }
        listScroll.clamp();
    }

    /** The device page's x offset for this frame: negative while entering or leaving, 0 at rest. */
    private float devPageOffset() {
        if (!pages.is(Page.DEVICE)) return 0f;
        float t = Math.min(1f, (System.nanoTime() - devSlideNano) / (float) DEV_SLIDE_NANOS);
        if (devSlidingOut) return -PANEL_W * easeOut(t);
        return -PANEL_W * (1f - easeOut(t));
    }

    /** Called every frame: a finished slide-out lands on the page that was asked for. */
    private void settleDevPage() {
        if (devSlidingOut && System.nanoTime() - devSlideNano >= DEV_SLIDE_NANOS) {
            devSlidingOut = false;
            pages.setCurrent(pendingPage == null ? Page.LIST : pendingPage);
            pendingPage = null;
        }
    }

    private void select(GlobalPos pos) {
        ItemStack h = handy();
        if (h.isEmpty()) return;
        if (nameInput.isFocused()) cancelName();
        h.set(ModDataComponents.HANDY_SELECTED_DEVICE, pos);
        HandyClient.action(HandyActions.SELECT, 0, pos);
    }

    private void sendAtSelected(int action) {
        GlobalPos pos = selectedPos();
        if (wikiRows != null) {
            wikiAct(action, pos);
            return;
        }
        if (handy().isEmpty()) return;
        if (pos == null) {
            // Silence here was read as "the button does nothing" on the real device (2026-09-05).
            SoundHandyHudRenderer.toast(
                    Component.translatable("message.spatialaudiosystem.sound_handy.no_selection").getString(), 0xFFFF55);
            return;
        }
        HandyClient.action(action, 0, pos);
    }

    /**
     * "Open device": the device screen reads this client's copy of the block entity, so the
     * chunk must be here. The server checks the chunk map too, but the client is the one
     * that knows what it holds - a missing copy would throw inside the menu's client
     * constructor, so it is refused here first with the same message.
     */
    /**
     * The stand-in's play / stop on its own rows, as the list the server pushes after one would read: a loaded device
     * with a medium plays, a stop stops it. A test sounds for the holder alone and changes no row.
     */
    private void wikiAct(int action, GlobalPos pos) {
        for (int i = 0; pos != null && i < wikiRows.size(); i++) {
            HandyDeviceRow r = wikiRows.get(i);
            if (!r.pos().equals(pos) || !r.loaded()) continue;
            boolean playing = action == HandyActions.PLAY ? r.hasMedium() : action != HandyActions.STOP && r.playing();
            wikiRows.set(i, new HandyDeviceRow(r.pos(), r.name(), r.loaded(), playing, r.hasMedium(), r.hasBoard(),
                    r.mediumFile(), r.mediumFormat()));
        }
    }

    private void openRemote() {
        // The stand-in's devices are nowhere in the world: its page goes on with the device screen's own stand-in.
        if (wikiRows != null) return;
        GlobalPos pos = selectedPos();
        Minecraft mc = Minecraft.getInstance();
        if (pos == null || handy().isEmpty() || mc.level == null) return;
        boolean here = mc.level.dimension().equals(pos.dimension())
                && mc.level.getBlockEntity(pos.pos()) instanceof PlaybackDeviceBlockEntity;
        if (!here) {
            SoundHandyHudRenderer.toast(
                    Component.translatable("message.spatialaudiosystem.sound_handy.too_far").getString(), 0xFFFF55);
            return;
        }
        // The device screen the server opens next draws this panel behind itself and returns to it.
        behind = this;
        HandyClient.action(HandyActions.OPEN, 0, pos);
    }

    private void setHudShown(boolean shown) {
        ItemStack h = handy();
        if (h.isEmpty()) return;
        if (shown) h.remove(ModDataComponents.HANDY_HUD_HIDDEN);
        else h.set(ModDataComponents.HANDY_HUD_HIDDEN, true);
        HandyClient.action(HandyActions.SET_HUD, shown ? 0 : 1, null);
    }

    private void beginName() {
        // A press on the box being edited keeps the edit: it used to start over from the stored name (改善1, 2026-10-07).
        if (nameInput.isFocused()) return;
        HandyDeviceRow r = selectedRow();
        if (r == null) return;
        nameInput.setValue(r.name());
        nameInput.focus();
    }

    private void submitName() {
        GlobalPos pos = selectedPos();
        if (wikiRows != null) {
            // The stand-in renames its own row, as the registry would (sanitised, empty = no name).
            int i = selectedIndex();
            if (i >= 0) {
                HandyDeviceRow r = wikiRows.get(i);
                String name = SoundDeviceRegistry.sanitizeName(nameInput.value());
                wikiRows.set(i, new HandyDeviceRow(r.pos(), name == null ? "" : name, r.loaded(), r.playing(),
                        r.hasMedium(), r.hasBoard(), r.mediumFile(), r.mediumFormat()));
            }
        } else if (pos != null && !handy().isEmpty()) {
            HandyClient.rename(pos, nameInput.value());
        }
        nameInput.blur();
    }

    private void cancelName() {
        nameInput.blur();
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (nameInput.isFocused() && nameInput.charTyped(codePoint)) return true;
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (closing) return true;
        if (nameInput.isFocused()) {
            // Enter submits and Escape cancels inside the controller; every other key is the
            // input's too (the inventory key must not close the screen mid-name).
            nameInput.keyPressed(keyCode);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
