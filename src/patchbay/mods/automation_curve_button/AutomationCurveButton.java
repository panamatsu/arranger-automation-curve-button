package patchbay.mods.automation_curve_button;

import bitwig.obf.Tgk; // an automation lane
import bitwig.obf.VB1; // whether a lane is in the time selection
import bitwig.obf.aXu; // the pop-up browser
import bitwig.obf.bih; // the time selection
import bitwig.obf.dpl; // a window's mouse and key event dispatcher
import bitwig.obf.duG; // a window
import bitwig.obf.dve; // the base of all widgets
import bitwig.obf.eoW; // a mouse button
import bitwig.obf.eoY; // a mouse button pressed, as the window gets it
import bitwig.obf.eoZ; // a mouse button released, as the window gets it
import bitwig.obf.eox; // an input event
import bitwig.obf.eoK; // an input event that carries the modifier keys
import bitwig.obf.eoL; // an input event at a place in a window
import bitwig.obf.epf; // the mouse moved
import bitwig.obf.eoQ; // a key event
import bitwig.obf.eoR; // a key pressed
import bitwig.obf.dpN; // the toolkit, with its mouse cursors
import bitwig.obf.drX; // a widget's handler for the mouse: its cursor
import bitwig.obf.eoV; // the modifier keys
import bitwig.obf.GVR; // a lane's automation
import bitwig.obf.LEn; // a lane's document link
import bitwig.obf.shO; // what a clip is placed on
import bitwig.obf.Bz; // placement options
import bitwig.obf.yiy; // an automation lane with its own automation
import com.bitwig.flt.document.core.master.vPI; // a clip placement's undo record
import bitwig.obf.bU; // a document's object factory
import bitwig.obf.iok; // a colour
import bitwig.obf.la1; // an automation clip's curve content
import bitwig.obf.nBn; // an automation clip being made from a file
import bitwig.obf.oEP; // a curve, as its file holds it
import bitwig.obf.uoz; // a place clips go on the arranger's timeline
import com.bitwig.flt.app.TL; // the application, which knows the user folder
import com.bitwig.flt.prefs.cEc; // the saved settings
import bml.api.Arg;
import bml.api.At;
import bml.api.Bml;
import bml.api.Hook;
import bml.api.This;
import com.bitwig.base.geom.BZG; // a place in a window, in pixels
import com.bitwig.base.geom.DlD; // a rectangle of longs
import com.bitwig.flt.widget.core.timeline.DCf; // a timeline lane that can be in the time selection
import com.bitwig.flt.widget.core.timeline.myn; // an arranger automation lane's timeline
import com.bitwig.flt.widget.core.timeline.wUk; // the base of timeline widgets
import com.bitwig.graphics.SYo; // the canvas
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * A + button in the top-right corner of a time selection on an arranger automation lane. It is painted over the
 * lane, after Bitwig's own time selection, wherever Bitwig paints that selection. A left click on it never reaches
 * Bitwig (so the selection stays as it is): it opens the pop-up browser on curves for that lane. Left of it, where
 * the selection has room, a dice button puts a random curve from the user library's Curves folder there instead.
 */
public final class AutomationCurveButton {
    static final Bml.Mod MOD = Bml.mod("automation-curve-button");
    private static final Set<String> SAID = new HashSet<>();

    /** The pill's height at most and at least, and its gap from the selection, in unscaled pixels. */
    private static final double PILL_H = 20;
    private static final double PILL_MIN_H = 12;
    private static final double GAP = 4;

    private static iok rgb(int r, int g, int b) {
        return new iok(r / 255f, g / 255f, b / 255f, 1f);
    }

    private static final iok FILL = rgb(0x30, 0x30, 0x30);
    private static final iok FILL_HOVER = rgb(0x40, 0x40, 0x40);
    private static final iok EDGE = rgb(0x4a, 0x4a, 0x4a);
    private static final iok DIVIDER = rgb(0x22, 0x22, 0x22);
    private static final iok ICON = rgb(0xc4, 0xc4, 0xc4);
    private static final iok SHADOW = new iok(0f, 0f, 0f, 0.35f);
    private static final iok SHADOW_SOFT = new iok(0f, 0f, 0f, 0.20f);
    private static final iok HIGHLIGHT = new iok(1f, 1f, 1f, 0.07f);
    /** The pill's look while Alt is held: Alt+click inserts an automation clip. */
    private static final iok CLIP_FILL = rgb(0x23, 0x40, 0x6b);
    private static final iok CLIP_FILL_HOVER = rgb(0x2d, 0x55, 0x90);
    private static final iok CLIP_EDGE = rgb(0x4f, 0x8f, 0xe8);
    private static final iok CLIP_DIVIDER = rgb(0x3d, 0x6a, 0xa8);
    private static final iok CLIP_ICON = rgb(0xcf, 0xe0, 0xff);
    private static final iok CLIP_ICON_HOVER = rgb(0xff, 0xff, 0xff);

    /** The button the mouse is over: its lane, and 1 for the curve button, 2 for the dice button. */
    private static volatile myn hoverLane;
    /** A mouse button is held (a time selection being dragged, say): the pill waits for its release. */
    private static volatile boolean mouseHeld;
    /** Lanes whose pill waits for the release. */
    private static final Set<myn> HELD = Collections.newSetFromMap(new WeakHashMap<>());
    private static volatile int hoverWhich;

    /** Alt is held, as the last input event said. */
    private static volatile boolean alt;

    /** Lanes whose last paint showed the button. */
    private static final Set<myn> SHOWN = Collections.newSetFromMap(new WeakHashMap<>());

    /** Set when a press was taken by the button: its release is taken too. */
    private static boolean swallowRelease;

    private AutomationCurveButton() {
    }

    private static void once(String what) {
        if (SAID.size() < 120 && SAID.add(what)) {
            MOD.log(what);
        }
    }

    // ---------------------------------------------------------------------
    // Where the button is
    // ---------------------------------------------------------------------

    /**
     * The pill, in the lane's own pixels: x, y, one button's width, the height, and one unscaled pixel. It
     * floats just right of the time selection, centred on the lane; when that is past the lane's visible
     * part it sits inside the selection's right edge instead.
     */
    private record Pill(double x, double y, double seg, double h, double unit, boolean inside) {
        double width() {
            return 2 * seg + unit;
        }

        double dice() {
            return x + seg + unit;
        }
    }

    /** The pill of a lane, or null when none is shown. */
    private static Pill button(myn lane) {
        if (!lane.my_() || !lane.mC_().UNj()) { // Bitwig shows the time selection on this lane
            return null;
        }
        if (!(lane instanceof DCf row) || row.ma_() == VB1.cfM) { // this lane is in the time selection
            return null;
        }
        bih selection = lane.tSS(); // the time selection
        double start = Math.min(selection.E3(), selection.eLY());
        double end = Math.max(selection.E3(), selection.eLY());
        if (!(end > start)) {
            return null;
        }
        double unit = lane.eLY(100L) / 100.0; // eLY: a length scaled to pixels at the interface zoom
        double laneH = lane.yiX(); // the lane's height
        double h = Math.min(Math.round(PILL_H * unit), Math.floor(laneH - 4 * unit));
        if (h < PILL_MIN_H * unit) {
            return null; // the lane is too low
        }
        double seg = h + Math.round(4 * unit);
        double w = 2 * seg + unit;
        double gap = Math.round(GAP * unit);
        double left = lane.r_(start); // r_: a time in beats to the lane's x
        double right = lane.r_(end); // the same for the end
        DlD seen = lane.kf(); // the lane's visible part
        double seenLeft = seen.FzB(), seenRight = seen.FzB() + seen.UNj();
        if (right <= seenLeft || left >= seenRight) {
            return null;
        }
        double x = Math.round(right + gap);
        boolean inside = false;
        if (x + w > seenRight - 2 * unit) {
            x = Math.round(Math.min(right, seenRight) - gap - w);
            inside = true;
            if (x < Math.max(left, seenLeft) + gap) {
                return null; // no room
            }
        }
        double y = Math.round((laneH - h) / 2);
        return new Pill(x, y, seg, h, unit, inside);
    }

    // ---------------------------------------------------------------------
    // Painting
    // ---------------------------------------------------------------------

    /** Where each lane's pill was last painted. */
    private static final java.util.Map<myn, Pill> PAINTED = new WeakHashMap<>();

    /**
     * The pill is painted outside the time selection, where Bitwig repaints only what it changed: when the pill
     * moves or goes, the whole lane is repainted once, so no old copy stays behind.
     */
    private static void moved(myn lane, Pill now) {
        Pill before = PAINTED.get(lane);
        if (now == null ? before == null : now.equals(before)) {
            return;
        }
        if (now == null) {
            PAINTED.remove(lane);
        } else {
            PAINTED.put(lane, now);
        }
        if (before == null) {
            return; // nothing old to clear
        }
        com.bitwig.flt.app.CHR.Grk().runAtEndOfCurrentEvent(() -> repaint(lane)); // the application; after the event in progress
    }

    private static final double KAPPA = 0.5523; // a quarter circle as a cubic

    /** Starts a new path: a rectangle with its left and/or right corners rounded. */
    private static void roundRect(SYo g, double x, double y, double w, double h, double r, boolean roundLeft,
            boolean roundRight) {
        double rl = roundLeft ? r : 0, rr = roundRight ? r : 0, kl = rl * KAPPA, kr = rr * KAPPA;
        g.nVd(); // new path
        g.MRY(x + rl, y); // move to
        g.cfM(x + w - rr, y); // line to
        if (rr > 0) g.cfM(x + w - rr + kr, y, x + w, y + rr - kr, x + w, y + rr); // curve to
        g.cfM(x + w, y + h - rr);
        if (rr > 0) g.cfM(x + w, y + h - rr + kr, x + w - rr + kr, y + h, x + w - rr, y + h); // cfM with six values: a curve
        g.cfM(x + rl, y + h); // cfM with two values: a line
        if (rl > 0) g.cfM(x + rl - kl, y + h, x, y + h - rl + kl, x, y + h - rl); // a curve
        g.cfM(x, y + rl); // a line
        if (rl > 0) g.cfM(x, y + rl - kl, x + rl - kl, y, x + rl, y); // a curve
    }

    private static void fill(SYo g, iok colour) {
        g.Hnt(colour); // fill colour
        g.wGc(); // fill
    }

    private static void stroke(SYo g, iok colour, double width) {
        g.MRY(colour); // stroke colour
        g.IwV(width); // line width
        g.hbP(); // stroke
    }

    private static void dot(SYo g, double x, double y, double r, iok colour) {
        g.nVd(); // a new path
        g.MRY(x, y, r); // circle
        fill(g, colour);
    }

    /** The curve icon: an S curve between two nodes, in a box of side s. */
    private static void iconCurve(SYo g, double x, double y, double s, iok c) {
        double k = s / 16;
        g.nVd(); // a new path
        g.MRY(x + 3 * k, y + 12.5 * k); // move to
        g.cfM(x + 8 * k, y + 12.5 * k, x + 8 * k, y + 3.5 * k, x + 13 * k, y + 3.5 * k); // a curve
        stroke(g, c, 1.5 * k);
        dot(g, x + 3 * k, y + 12.5 * k, 1.7 * k, c);
        dot(g, x + 13 * k, y + 3.5 * k, 1.7 * k, c);
    }

    /** The clip icon (Alt): a curve inside a clip with its header. */
    private static void iconClip(SYo g, double x, double y, double s, iok c) {
        double k = s / 16;
        roundRect(g, x + 2 * k, y + 3 * k, 12 * k, 10 * k, 1.5 * k, true, true);
        g.cfM(x + 3.5 * k, y + 3 * k); // back to the start: close the outline
        stroke(g, c, 1.3 * k);
        roundRect(g, x + 2 * k, y + 3 * k, 12 * k, 2.4 * k, 1 * k, true, true);
        fill(g, c);
        g.nVd(); // a new path
        g.MRY(x + 4.5 * k, y + 11 * k); // move to
        g.cfM(x + 7.5 * k, y + 11 * k, x + 8.5 * k, y + 7 * k, x + 11.5 * k, y + 7 * k); // a curve
        stroke(g, c, 1.3 * k);
    }

    /** The dice icon: a rounded square with three pips on a diagonal. */
    private static void iconDice(SYo g, double x, double y, double s, iok c) {
        double k = s / 16;
        roundRect(g, x + 2.5 * k, y + 2.5 * k, 11 * k, 11 * k, 2.5 * k, true, true);
        g.cfM(x + 5 * k, y + 2.5 * k); // close the outline
        stroke(g, c, 1.3 * k);
        for (double p : new double[] {5.5, 8, 10.5}) {
            dot(g, x + p * k, y + p * k, 1.15 * k, c);
        }
    }

    /** A timeline's top layer, painted last: the pill beside the time selection. */
    @Hook(id = "paint", target = wUk.class, method = "MRY(Lcom/bitwig/graphics/SYo;)V", at = At.BEFORE_RETURN,
            allReturns = true)
    public static void paint(@This wUk timeline, @Arg(0) SYo canvas) {
        if (!(timeline instanceof myn lane)) {
            return;
        }
        Pill p;
        try {
            p = button(lane);
        } catch (Throwable t) {
            once("paint failed: " + t);
            return;
        }
        if (p != null && mouseHeld) {
            HELD.add(lane); // shown once the button is released
            p = null;
        }
        moved(lane, p);
        if (p == null) {
            SHOWN.remove(lane);
            if (hoverLane == lane) {
                hoverLane = null;
            }
            return;
        }
        SHOWN.add(lane);
        canvas.qoU(); // save
        try {
            boolean clip = alt;
            int hover = hoverLane == lane ? hoverWhich : 0;
            double x = p.x(), y = p.y(), h = p.h(), w = p.width(), seg = p.seg(), u = p.unit(), r = h / 2;
            // shadow
            roundRect(canvas, x, y + 2 * u, w, h, r, true, true);
            fill(canvas, SHADOW);
            roundRect(canvas, x - u, y + u, w + 2 * u, h + u, r, true, true);
            fill(canvas, SHADOW_SOFT);
            // body
            roundRect(canvas, x, y, w, h, r, true, true);
            fill(canvas, clip ? CLIP_FILL : FILL);
            canvas.cfM(x + r / 2, y + u / 2, w - r, u, HIGHLIGHT); // the top light of a raised button
            if (hover == 1) {
                roundRect(canvas, x, y, seg, h, r, true, false);
                fill(canvas, clip ? CLIP_FILL_HOVER : FILL_HOVER);
            } else if (hover == 2) {
                roundRect(canvas, p.dice(), y, seg, h, r, false, true);
                fill(canvas, clip ? CLIP_FILL_HOVER : FILL_HOVER);
            }
            canvas.cfM(x + seg, y + 4 * u, u, h - 8 * u, clip ? CLIP_DIVIDER : DIVIDER); // fills a rectangle
            double is = Math.round(h * 0.72);
            iok normal = clip ? CLIP_ICON : ICON;
            iok lit = clip ? CLIP_ICON_HOVER : lane.PEn().jFL().cfM((dve) lane); // the theme's "Accent (default)"
            double iy = y + (h - is) / 2;
            if (clip) {
                iconClip(canvas, x + (seg - is) / 2, iy, is, hover == 1 ? lit : normal);
            } else {
                iconCurve(canvas, x + (seg - is) / 2, iy, is, hover == 1 ? lit : normal);
            }
            iconDice(canvas, p.dice() + (seg - is) / 2, iy, is, hover == 2 ? lit : normal);
            // outline
            roundRect(canvas, x + u / 2, y + u / 2, w - u, h - u, r - u / 2, true, true);
            canvas.cfM(x + u / 2 + r, y + u / 2); // close the outline
            stroke(canvas, clip ? CLIP_EDGE : EDGE, u);
        } catch (Throwable t) {
            once("paint failed: " + t);
        } finally {
            canvas.ucQ(); // restore
        }
    }

    // ---------------------------------------------------------------------
    // Fitting the curve to the selection
    // ---------------------------------------------------------------------

    /** The length, in beats, the next curve made into a clip is stretched to, and until when that applies. */
    private static volatile double fitLength = Double.NaN;
    private static volatile long fitUntil;
    /** The button's insertion writes points into the lane instead of placing a clip. */
    private static volatile boolean pointsMode;
    /** The stretched content of the last curve the button's insertion made into a clip. */
    private static volatile la1 lastContent;

    /**
     * Each clip an insertion places on a lane: for the button's insertion in points mode, the clip's content is
     * written into the lane's automation instead, cutting away the automation clips under the selection (inside
     * Bitwig's Undo step for the insertion). If that fails, the clip is placed after all.
     */
    @Hook(id = "place", target = yiy.class, method = "cfM(LKe;DLcom/bitwig/flt/document/core/master/uFf;LBz;)V",
            at = At.REPLACE_CALL, callOwner = nBn.class,
            call = "cfM(LshO;DLBz;Lcom/bitwig/flt/document/core/master/vPI;)V", occurrence = 1)
    public static void place(nBn clip, shO lane, double time, Bz options, vPI record) {
        la1 content = lastContent;
        if (pointsMode && content != null && System.nanoTime() < fitUntil && lane instanceof yiy own) {
            try {
                GVR automation = own.LaE(); // its automation
                String problem = automation == null ? "the lane has no automation"
                        : PointsEdit.write(automation, content, time, fitLength, options);
                if (problem == null) {
                    lastContent = null;
                    insertionDone();
                    restoreSelection(own);
                    return;
                }
                MOD.log(problem + "; inserting an automation clip instead");
            } catch (Throwable t) {
                // A lane Bitwig has just created for this insertion takes no points inside it: write them
                // right after, as an Undo step of their own.
                MOD.log("writing the points inside the insertion failed (" + t + "); writing them after it");
                writeLater(own, content, time, fitLength, options);
                lastContent = null;
                insertionDone();
                restoreSelection(own);
                return;
            }
        } else if (!pointsMode && content != null && System.nanoTime() < fitUntil && lane instanceof yiy own) {
            // The button's clip replaces what was under the selection: clips there are cut away first.
            try {
                GVR automation = own.LaE(); // the lane's own automation
                if (automation != null) {
                    PointsEdit.clear(automation, time, time + fitLength, options);
                }
            } catch (Throwable t) {
                MOD.log("clearing under the new clip failed", t);
            }
            lastContent = null;
            insertionDone();
            clip.cfM(lane, time, options, record); // Bitwig places the clip
            restoreSelection(lane);
            return;
        }
        boolean ours = content != null && System.nanoTime() < fitUntil; // a button's insertion, placed as a clip after all
        if (ours) {
            lastContent = null;
            insertionDone();
        }
        clip.cfM(lane, time, options, record); // Bitwig places the clip
        if (ours) {
            restoreSelection(lane);
        }
    }

    /** Writes the points after the current event, as their own Undo step. */
    private static void writeLater(yiy lane, la1 content, double time, double length, Bz options) {
        com.bitwig.flt.app.CHR.Grk().runAtEndOfCurrentEvent(() -> {
            com.bitwig.flt.document.core.master.IOJ change = null;
            try {
                LEn link = lane.MYI(); // its document link
                if (!(link != null && link.cc_() instanceof com.bitwig.ramona.core.oDc document)) {
                    MOD.log("the lane's document can't be found; no points written");
                    return;
                }
                change = new com.bitwig.flt.document.core.master.IOJ();
                if (!change.cfM(document, "Insert Curve")) { // begin an Undo step of this name
                    change = null;
                    MOD.log("the Undo step couldn't be started; no points written");
                    return;
                }
                GVR automation = lane.LaE(); // the lane's own automation
                String problem = automation == null ? "the lane has no automation"
                        : PointsEdit.write(automation, content, time, length, options);
                if (problem != null) {
                    MOD.log(problem);
                }
            } catch (Throwable t) {
                MOD.log("writing the points after the insertion failed", t);
            } finally {
                if (change != null) {
                    try {
                        change.MRY(); // finish
                    } catch (Throwable t) {
                        MOD.log("finishing the Undo step failed", t);
                    }
                }
            }
        });
    }

    /** The time selection a button's insertion was made from, and its range. */
    private static volatile bih fromSelection;
    private static volatile double fromStart;
    private static volatile double fromEnd;

    static void rememberSelection(bih selection, double start, double end) {
        fromSelection = selection;
        fromStart = start;
        fromEnd = end;
    }

    /**
     * After a button's insertion: when the lane is no longer in the time selection (a lane Bitwig has just created
     * for it is a new object, so the selection lost it), the selection is put back on the lane over the same range.
     */
    private static void restoreSelection(Object lane) {
        bih selection = fromSelection;
        double start = fromStart, end = fromEnd;
        fromSelection = null;
        if (selection == null || !(lane instanceof com.bitwig.ramona.core.OLR object)) {
            return;
        }
        com.bitwig.flt.app.CHR.Grk().runAtEndOfCurrentEvent(() -> {
            try {
                var model = selection.FzB(); // the time selection's model
                List<?> on = model.E3(); // what it is on
                boolean kept = on.contains(object);
                if (kept) {
                    return;
                }
                if (model instanceof bitwig.obf.HOH arranger) {
                    // An empty selection has no link to the arranger's lanes yet (it comes from the objects it is
                    // on): the base call puts it on the lane, which makes that link; then the arranger's own call.
                    arranger.UNj(object);
                    if (arranger.XO() != null) { // the arranger the selection is linked to
                        arranger.cfM(object); // the arranger's own call: on this lane
                    }
                } else {
                    model.cfM(object); // puts the selection on this lane
                }
                selection.cfM(start, end); // over the same range
            } catch (Throwable t) {
                MOD.log("putting the time selection back failed", t);
            }
        });
    }

    /** Until when a button's insertion is under way: presses on the buttons wait for it. */
    private static volatile long busyUntil;

    private static void insertionDone() {
        busyUntil = 0;
    }

    static boolean busy() {
        return System.nanoTime() < busyUntil;
    }

    /** The button's insertion is about to make its curve into a clip: stretch it to the selection. */
    static void fitNext(double length, boolean asPoints) {
        fitLength = length;
        pointsMode = asPoints;
        lastContent = null;
        fitUntil = System.nanoTime() + 10_000_000_000L; // the file is read within this time, or never
        busyUntil = System.nanoTime() + 3_000_000_000L; // the buttons wait for it, at most this long
    }

    /**
     * A curve becomes an automation clip's content: Bitwig places its points at 4 beats per curve unit, so the
     * clip lasts 4 times the curve's length. For the button's insertion the scale is the selection's length over
     * the curve's, so the clip fills the selection exactly (its loop scales with it).
     */
    @Hook(id = "fit", target = nBn.class, method = "MRY(LoEP;LbU;)V", at = At.REPLACE_CALL,
            callOwner = la1.class, call = "cfM(LbU;DLoEP;)Lla1;", occurrence = 1)
    public static la1 curveContent(bU factory, double start, oEP curve) {
        double length = fitLength;
        try {
            if (length > 0 && System.nanoTime() < fitUntil) {
                double units = curve.nVd(); // the curve's own length
                if (units > 0) {
                    fitUntil = Math.min(fitUntil, System.nanoTime() + 500_000_000L); // the rest of this file's curves
                    la1 content = la1.cfM(factory, start, length, length / units, curve);
                    // Bitwig plays one curve unit (or the curve's loop region): the button's clip plays it all.
                    var range = content.MIO();
                    range.TD2().wGc(0.0); // play start
                    range.wYK().wGc(length); // play end
                    range.luv().wGc(0.0); // loop start
                    range.luv().eLY(length); // loop end
                    lastContent = content;
                    return content;
                }
            }
        } catch (Throwable t) {
            MOD.log("fitting the curve failed; it keeps its own length", t);
        }
        return la1.cfM(factory, start, curve); // the curve at its own length, as Bitwig makes it
    }

    // ---------------------------------------------------------------------
    // Clicking
    // ---------------------------------------------------------------------

    /** A press on a button: the lane, and whether it is the dice button. */
    private record Hit(myn lane, boolean dice) {
    }

    /** The button at a press, or null. */
    private static Hit laneAt(eoY event) {
        if (SHOWN.isEmpty() || event.FzB() != eoW.cfM) { // the left button
            return null;
        }
        double x = event.wGc(), y = event.eLY(); // in window pixels
        for (myn lane : new ArrayList<>(SHOWN)) {
            try {
                int which = hits(lane, event, x, y);
                if (which != 0) {
                    return new Hit(lane, which == 2);
                }
            } catch (Throwable t) { // a lane Bitwig has taken down (rebuilt after an edit, say)
                SHOWN.remove(lane);
            }
        }
        return null;
    }


    /** Which of a lane's buttons a mouse event is on: 0 none, 1 the curve button, 2 the dice button. */
    private static int hits(myn lane, eoL event, double x, double y) {
        duG window = lane.jg_(); // the lane's window
        Object handle = event.ODA(); // the native window the event came from
        // Pus(): the window's native handle. Never kx_(): that makes the handle (on the main window it
        // reconfigures it, and Bitwig then closes every open menu).
        Object own = window == null ? null : window.Pus();
        boolean sameWindow = own != null && (handle == own || own.equals(handle));
        Pill p = button(lane);
        BZG at = lane.ihs(); // the lane's place in the window
        double lx = x - at.FzB(), ly = y - at.hUR();
        if (!sameWindow || p == null) {
            return 0;
        }
        if (ly < p.y() || ly >= p.y() + p.h() || lx < p.x() || lx >= p.x() + p.width()) {
            return 0;
        }
        int which = lx < p.x() + p.seg() + p.unit() / 2 ? 1 : 2;
        DlD seen = lane.kf(); // the lane's visible part (a popup is a window of its own)
        if (lx < seen.FzB() || lx >= seen.FzB() + seen.UNj() || ly < seen.IwV() || ly >= seen.IwV() + seen.hUR()) {
            return 0;
        }
        return which;
    }

    /** A mouse move: notes which button it is over, and repaints the lanes whose hover changed. */
    private static void hover(epf move) {
        myn over = null;
        int which = 0;
        double x = move.wGc(), y = move.eLY(); // in window pixels
        for (myn lane : new ArrayList<>(SHOWN)) {
            try {
                which = hits(lane, move, x, y);
                if (which != 0) {
                    over = lane;
                    break;
                }
            } catch (Throwable t) {
                SHOWN.remove(lane);
            }
        }
        myn before = hoverLane;
        if (over == before && which == hoverWhich) {
            return;
        }
        hoverLane = over;
        hoverWhich = which;
        for (myn lane : new myn[] {before, over}) {
            if (lane != null) {
                try {
                    lane.qlO(); // repaint
                } catch (Throwable ignored) {
                    SHOWN.remove(lane);
                }
            }
        }
    }

    /** Every input event: notes whether Alt is held and which button the mouse is over, and repaints. */
    @Hook(id = "modifiers", target = dpl.class, method = "cfM(Leox;)V", at = At.ENTRY)
    public static void input(@Arg(0) eox event) {
        try {
            if (event instanceof epf move && !SHOWN.isEmpty()) {
                hover(move);
            }
        } catch (Throwable t) {
            once("hover failed: " + t);
        }
        try {
            held(event);
        } catch (Throwable t) {
            once("mouse buttons failed: " + t);
        }
        try {
            Boolean now = null;
            if (event instanceof eoQ key && key.IwV() != null && key.IwV().Hnt().IwV()) { // the key is Alt
                // The Alt key itself: its event carries the modifiers as they were before it.
                now = event instanceof eoR; // pressed, or else released
            } else if (event instanceof eoK withKeys && withKeys.TMF() != null) {
                now = withKeys.TMF().IwV(); // Alt
            }
            if (now != null) {
                if (now != alt) {
                    alt = now;
                    for (myn lane : new ArrayList<>(SHOWN)) {
                        try {
                            lane.qlO(); // repaint
                        } catch (Throwable ignored) {
                            SHOWN.remove(lane);
                        }
                    }
                }
            }
        } catch (Throwable t) {
            once("modifiers failed: " + t);
        }
    }

    /** Notes whether a mouse button is held; when it is released, paints the pills that waited for it. */
    private static void held(eox event) {
        boolean now;
        // Only the left button: it drags the time selection. Other buttons leave the lanes alone (repainting
        // a lane right after a right-click closes the context menu its track header has just opened).
        if (event instanceof eoY press) {
            if (press.FzB() != eoW.cfM) { // not the left button
                return;
            }
            // A press on the pill itself (the press hook takes it) leaves the pill where it is.
            now = laneAt(press) == null;
        } else if (event instanceof eoZ release) {
            if (release.FzB() != eoW.cfM) { // not the left button
                return;
            }
            now = false;
        } else if (event instanceof eoK withKeys && withKeys.E3() != null) { // E3: the mouse buttons held
            now = withKeys.E3().Hnt(eoW.cfM); // the left button down (set right if a release went elsewhere)
        } else {
            return;
        }
        if (now == mouseHeld) {
            return;
        }
        mouseHeld = now;
        if (now) {
            hoverLane = null;
            for (myn lane : new ArrayList<>(SHOWN)) {
                repaint(lane);
            }
        } else {
            // After Bitwig has handled the release (the selection is final by then).
            com.bitwig.flt.app.CHR.Grk().runAtEndOfCurrentEvent(() -> {
                List<myn> lanes = new ArrayList<>(HELD);
                HELD.clear();
                for (myn lane : lanes) {
                    repaint(lane);
                }
            });
        }
    }

    private static void repaint(myn lane) {
        try {
            lane.qlO();
        } catch (Throwable ignored) {
            SHOWN.remove(lane);
            HELD.remove(lane);
        }
    }

    /** The mouse cursor while hovering: the plain arrow over the pill, whatever the lane under it wants. */
    @Hook(id = "cursor", target = dpl.class, method = "cfM(LduG;DDDDDDJLeoV;ZLepa;ZZDI)V", at = At.REPLACE_CALL,
            callOwner = drX.class, call = "MRY(DDLeoV;)Lcom/bitwig/windowing_system/gJi;", occurrence = 1)
    public static com.bitwig.windowing_system.gJi cursor(drX handler, double x, double y, eoV keys) {
        if (hoverLane != null && hoverWhich != 0) {
            return dpN.Scv; // the arrow
        }
        return handler.MRY(x, y, keys); // the widget's own cursor
    }

    /** A press, as the window hands it on: one on the button opens the browser and goes no further. */
    @Hook(id = "press", target = dpl.class, method = "cfM(Leox;)V", at = At.REPLACE_CALL,
            callOwner = dpl.class, call = "cfM(LeoY;)V", occurrence = 1)
    public static void press(dpl dispatcher, eoY event) {
        Hit hit = null;
        try {
            if (dispatcher.E3 == null) { // no drag in progress
                hit = laneAt(event);
            }
        } catch (Throwable t) {
            once("press failed: " + t);
        }
        if (hit == null) {
            dispatcher.cfM(event); // Bitwig's own handling
            return;
        }
        swallowRelease = true;
        boolean asClip = false;
        try {
            asClip = event.TMF() != null && event.TMF().IwV(); // Alt+click: an automation clip
        } catch (Throwable t) {
            once("reading the modifiers failed: " + t);
        }
        if (busy()) {
            return;
        }
        if (hit.dice()) {
            random(hit.lane(), !asClip);
        } else {
            open(hit.lane(), !asClip);
        }
    }

    /** The release that ends a press the button took. */
    @Hook(id = "release", target = dpl.class, method = "cfM(Leox;)V", at = At.REPLACE_CALL,
            callOwner = dpl.class, call = "cfM(LeoZ;)V", occurrence = 1)
    public static void release(dpl dispatcher, eoZ event) {
        if (swallowRelease) {
            swallowRelease = false;
            return;
        }
        dispatcher.cfM(event); // Bitwig's own handling
    }

    /** The folder the dice button picks from: the curves in the user's library, subfolders included. */
    private static java.nio.file.Path curvesFolder() {
        String chosen = cEc.IwV().dEI(); // the settings' "My Library" folder, empty when the user hasn't moved it
        java.nio.file.Path library = chosen == null || chosen.isBlank()
                ? TL.hIO().BBT().toPath() // the library in Bitwig's own user folder
                : java.nio.file.Path.of(chosen);
        return library.resolve("Curves");
    }
    private static final java.util.Random DICE = new java.util.Random();
    private static String lastPick;

    /** The curve files in the folder, read anew each time so new ones count at once. */
    private static List<String> curveFiles(java.nio.file.Path folder) {
        List<String> files = new ArrayList<>();
        if (!java.nio.file.Files.isDirectory(folder)) return files;
        try (var walk = java.nio.file.Files.walk(folder)) {
            walk.filter(java.nio.file.Files::isRegularFile)
                    .filter(f -> f.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".bwcurve"))
                    .forEach(f -> files.add(f.toString()));
        } catch (Throwable t) {
            MOD.log("reading the curves folder failed", t);
        }
        Collections.sort(files);
        return files;
    }

    /** Puts a random curve from the folder on the lane's part of the time selection (not the last one picked). */
    private static void random(myn lane, boolean asPoints) {
        try {
            Object target = lane.kTh(); // where its clips go
            if (!(target instanceof uoz place)) {
                MOD.log("the lane takes no clips: " + (target == null ? "none" : target.getClass().getName()));
                return;
            }
            java.nio.file.Path folder = curvesFolder();
            List<String> files = curveFiles(folder);
            if (files.isEmpty()) {
                MOD.log("no curves in " + folder);
                return;
            }
            List<String> choices = new ArrayList<>(files);
            if (choices.size() > 1) choices.remove(lastPick);
            String path = choices.get(DICE.nextInt(choices.size()));
            lastPick = path;
            bih selection = lane.tSS(); // the time selection
            double start = Math.min(selection.E3(), selection.eLY());
            double end = Math.max(selection.E3(), selection.eLY());
            rememberSelection(selection, start, end);
            CurveBrowseSession.insert(place, start, end, lane.mC_().mR_(), path, asPoints); // mC_().mR_(): the timeline's snapping
        } catch (Throwable t) {
            MOD.log("inserting a random curve failed", t);
        }
    }

    /** Opens the pop-up browser for the lane's part of the time selection. */
    private static void open(myn lane, boolean asPoints) {
        try {
            Tgk automation = lane.kIh(); // the lane's automation
            Object target = lane.kTh(); // where its clips go, as a drop on the lane uses
            if (!(target instanceof uoz place)) {
                MOD.log("the lane takes no clips: " + (target == null ? "none" : target.getClass().getName()));
                return;
            }
            bih selection = lane.tSS(); // the time selection
            double start = Math.min(selection.E3(), selection.eLY());
            double end = Math.max(selection.E3(), selection.eLY());
            rememberSelection(selection, start, end);
            CurveBrowseSession session = new CurveBrowseSession(automation, place, start, end, lane.mC_().mR_(), asPoints); // mC_().mR_(): the timeline's snapping
            aXu.cfM((dve) lane, session); // opens the pop-up browser
        } catch (Throwable t) {
            MOD.log("opening the browser failed", t);
        }
    }
}
