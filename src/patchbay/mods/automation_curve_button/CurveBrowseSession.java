package patchbay.mods.automation_curve_button;

import bitwig.obf.AQw; // what a browse session previews (none here)
import bitwig.obf.Tgk; // an automation lane
import bitwig.obf.XuI; // insertion options
import bitwig.obf.aXK; // a pop-up browser session
import bitwig.obf.aXs; // a pop-up browser session that inserts the file picked
import bitwig.obf.aXt; // a session's kind
import bitwig.obf.aXu; // the open pop-up browser
import bitwig.obf.cBi; // the pop-up browser's content filters
import bitwig.obf.cEv; // a content filter
import bitwig.obf.uoz; // a place clips go on the arranger's timeline
import bitwig.obf.OjS; // the timeline's snapping
import com.bitwig.base.io.z2y; // a file
import com.bitwig.flt.document.core.iface.clipboard.clip.ArrangerClipInsertionPoint;
import com.bitwig.flt.document.core.iface.pHd; // a project document
import com.bitwig.ramona.core.OLR; // a document object

/**
 * The pop-up browser session the button opens: curves and automation clips, as an automation slot's + in the
 * clip launcher offers them. The file picked goes on the lane as an automation clip at the selection's start,
 * through the same insertion point a drop on the lane uses.
 */
final class CurveBrowseSession extends aXs {
    private final Tgk lane;
    private final uoz place;
    private final double start;
    private final double end;
    private final OjS snapping;
    private final boolean asPoints;

    CurveBrowseSession(Tgk lane, uoz place, double start, double end, OjS snapping, boolean asPoints) {
        this.asPoints = asPoints;
        this.lane = lane;
        this.place = place;
        this.start = start;
        this.end = end;
        this.snapping = snapping;
    }

    /** Automation clips and curves, as an automation slot shows them. */
    @Override
    public cEv IwV() {
        return cBi.TtY;
    }

    /** The file picked: insert it, then close the browser. */
    @Override
    public void cfM(aXu browser) {
        try {
            String path = this.wGc(); // the file picked
            if (path != null && !path.isEmpty()) {
                insert(place, start, end, snapping, path, asPoints);
            }
        } catch (Throwable t) {
            AutomationCurveButton.MOD.log("inserting the curve failed", t);
        }
        this.lYc(); // close
    }

    /**
     * Inserts a curve file over {@code start..end} of a lane, as a drop on the lane does, stretched to that range:
     * as automation points, or as an automation clip.
     */
    static void insert(uoz place, double start, double end, OjS snapping, String path, boolean asPoints) {
        ArrangerClipInsertionPoint at = new ArrangerClipInsertionPoint(place, start, end, snapping, null);
        AutomationCurveButton.fitNext(end - start, asPoints);
        boolean done = at.cfM(new z2y(path), XuI.cfM, null); // inserts the file there, as a drop would
        if (!done) {
            AutomationCurveButton.MOD.log("the curve couldn't be inserted: " + path);
        }
    }

    @Override
    public AQw iHb() {
        return null;
    }

    /** The browser's title: "Select curve to use". */
    @Override
    public String ucQ() {
        return "curve_resource";
    }

    @Override
    public OLR hbP() {
        return lane instanceof OLR o ? o : null;
    }

    /** The project the curve goes in. */
    @Override
    public pHd ae_() {
        return (pHd) place.IwV(pHd.class); // the project the place is in
    }

    @Override
    public aXt LaE() {
        return aXt.nVd; // as an automation slot's session
    }

    @Override
    public boolean cfM(aXK other) {
        CurveBrowseSession o = (CurveBrowseSession) other;
        return o.lane == lane && o.start == start && o.end == end && o.asPoints == asPoints;
    }
}
