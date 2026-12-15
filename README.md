# Arranger: Curve Button on Automation Selections

Fills a time selection on an arranger automation lane with a curve. Select a time range on an automation lane and two buttons appear in the selection's top-right corner: the curve button (**+**) and a dice.

- **+**: opens Bitwig's pop-up browser on curves (and automation clips), as an empty automation slot's + does in the clip launcher. The item you pick fills the selection.
- **Dice**: puts a random curve there without the browser. It picks a `.bwcurve` file from the `Curves` folder of your library (the **My Library** location in Bitwig's settings, subfolders included), a different one on each click, and replaces the previous one.

Both buttons work the same way with a modifier:

- **Click**: the curve is written as ordinary automation points, replacing the points inside the selection. Automation clips under the selection are cut away there, as Clear Time Range does.
- **Alt+click**: the curve is inserted as an automation clip. While Alt is held, the buttons turn blue.

## Notes

- The buttons show on every automation lane the selection covers and act on the lane you click. The dice needs room in the selection, and the time selection stays as it is.
- A curve is stretched to the selection's length. An automation clip file keeps its own length and starts at the selection's start.
- Each insertion is one Undo step.

Built against Bitwig 6.1.4. Restart Bitwig after installing.
