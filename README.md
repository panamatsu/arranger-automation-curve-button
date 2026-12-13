# Arranger: Curve Button on Automation Selections

In the clip launcher, an empty slot on an automation lane has a **+** button that opens the pop-up browser on curves. This mod gives the arranger the same button: make a time selection on an automation lane, and a small **+** appears in the selection's top-right corner. Click it to open the pop-up browser on curves (and automation clips). The curve you pick fills the selection:

- **Click**: it is written into the lane's automation as ordinary automation points, replacing the points inside the selection. Automation clips under the selection are cut away there (as Clear Time Range does), so the new points are what plays.
- **Alt+click**: it is inserted as an automation clip. While Alt is held, the button turns blue.

## Random curve

Left of the **+**, where the selection has room, a dice button puts a random curve there without the browser: one of the `.bwcurve` files in your library's `Curves` folder (the **My Library** location in Bitwig's settings; subfolders included; the folder is read on each click, so new curves count at once). Click for automation points, Alt+click for an automation clip, as with the +. Each click picks another curve than the last, when there is more than one, and writes it over the previous one.

## Notes

- The button shows on every automation lane the time selection covers, and adds the curve to the lane you click.
- Clicking the button doesn't change the time selection.
- Either way, it is one Undo step.
- A curve is stretched to the selection's length: its shape spans the selection exactly. An automation clip file keeps its own length and starts at the selection's start, as when it is dropped on the lane.

Built against 6.1.4. Restart after installing.
