package patchbay.mods.automation_curve_button;

import bitwig.obf.DEl; // an automation point with a value and a curve
import bitwig.obf.GVR; // a lane's automation: its own curve and its automation clips
import bitwig.obf.PQT; // an automation curve: its points
import bitwig.obf.YvI; // a point as the curve inserts it
import bitwig.obf.Bz; // edit options
import bitwig.obf.gTM; // a range edit's mode
import bitwig.obf.dfo; // a point's value
import bitwig.obf.hMP; // a point the curve created
import bitwig.obf.jRs; // a point's kind
import bitwig.obf.la1; // an automation clip (and a clip's content)
import bitwig.obf.qae; // a point as the curve removes and indexes it
import bitwig.obf.vcm; // the curve's point factory
import java.util.ArrayList;
import java.util.List;

/**
 * Writes a curve's points into a lane's automation in place of an automation clip: the automation clips under the
 * selection are cut away there (as Bitwig's Clear Time Range does), and the points of the clip's content (already
 * stretched to the selection) go into the lane's own curve, replacing its points there. It runs inside the Undo
 * step Bitwig opened for the insertion.
 */
final class PointsEdit {
    private static final double EPS = 1e-9;
    private static final double OUTSIDE = 1e-6; // beats

    private PointsEdit() {
    }

    /** A point of the curve to write: its time from the curve's start, value (0..1) and curve (-1..1). */
    private record Point(double time, double value, double curve) {
    }

    /**
     * Writes {@code content}'s points over {@code start..start + length} of the lane's automation. Returns null when
     * done, else why it wasn't (nothing is changed then).
     */
    static String write(GVR automation, la1 content, double start, double length, Bz options) {
        List<Point> source = new ArrayList<>();
        PQT from = content.tp2(); // the content's curve
        if (from == null) return "the curve has no points";
        for (Object o : from.cfM()) { // its points
            if (o instanceof DEl p && o instanceof dfo v) {
                double t = p.x3t(); // its time, from the content's start
                if (t >= -EPS && t <= length + EPS) source.add(new Point(Math.max(0, Math.min(length, t)), v.tp2(), p.dS_()));
            }
        }
        if (source.isEmpty()) return "the curve has no points";
        PQT points = automation.tSS(); // the lane's own curve
        if (points == null) return "the lane has no automation curve";
        double end = start + length;
        boolean overClips = false;
        for (Object event : automation.cfM()) { // its automation clips
            if (event instanceof la1 clip && clip.x3t() < end - EPS && clip.QWG() > start + EPS) overClips = true; // x3t: start, QWG: end
        }
        if (overClips) clear(automation, start, end, options);
        double offset = start;
        Double entry = levelAt(points, start, true); // the lane's level where the curve comes in
        Double exit = levelAt(points, end, false); // and where it goes out
        removeInRange(points, start, end);
        if (entry != null) insertAfterEqual(points, start, entry); // keep the level up to the start: a step there
        for (Point s : source) {
            hMP point = insertAfterEqual(points, offset + s.time(), s.value());
            if (point instanceof DEl p) p.MRY(s.curve()); // its curve
        }
        if (exit != null) insertAfterEqual(points, end, exit); // and from the end on
        return null;
    }

    /** Cuts the automation clips under {@code start..end} away there, as Bitwig's Clear Time Range does. */
    static void clear(GVR automation, double start, double end, Bz options) {
        boolean overClips = false;
        for (Object event : automation.cfM()) { // its automation clips
            if (event instanceof la1 clip && clip.x3t() < end - EPS && clip.QWG() > start + EPS) overClips = true; // x3t: start, QWG: end
        }
        if (overClips) automation.cfM(start, end, gTM.cfM(), options); // clears the range, as Clear Time Range does
    }

    private static hMP insertAfterEqual(PQT points, double time, double value) {
        vcm factory = points.bS_(); // the curve's point factory
        hMP point = points.cfM(time, Math.max(0, Math.min(1, value)), jRs.MRY, 0.0, factory);
        if (point == null) throw new IllegalStateException("the curve created no point");
        int index = points.Hnt(time, false); // after the last point at that time
        points.Hnt((YvI) point, index); // insert
        points.MRY((qae) point); // index it
        return point;
    }

    /**
     * The lane's level just outside {@code time} (before it when {@code before}, else after it), as Bitwig evaluates
     * the curve, or null when the lane has no points. Read just outside so a step left there by an earlier insertion
     * gives the level around it, not the inserted curve's first or last value.
     */
    private static Double levelAt(PQT points, double time, boolean before) {
        boolean any = false;
        for (Object o : points.cfM()) if (o instanceof DEl) { any = true; break; }
        if (!any) return null;
        double at = before ? time - OUTSIDE : time + OUTSIDE;
        double level = points.cfM(at, before, points.wGc()); // the curve's value there
        return Double.isFinite(level) ? level : null;
    }

    private static void removeInRange(PQT points, double start, double end) {
        for (Object o : new ArrayList<>(points.cfM())) { // the points
            if (!(o instanceof DEl p)) continue;
            double t = p.x3t(); // its time
            if (Double.isFinite(t) && t >= start - EPS && t <= end + EPS) points.cfM((qae) p); // remove
        }
    }
}
