# Phase UI9: charts, the plan

| | |
|---|---|
| Status | The first stage is done, 2027-01-02, up to the publication; the report is `report.md` |
| Order | The owner, 2027-01-01: a module for charts in scala-ee-ui, with live updates through Scala EE Remote; "first only a line chart and a bar chart, but everything open for later charts and diagrams". On 2027-01-02: a chart is bars, or lines, or both |
| Design | ARCHITECTURE 12.1, 12.10, ADR-UI22, ADR-UI23 |
| Exit | The checks of the six packages below; B-UI11 to B-UI16 measured; the publication by the owner |

## What was asked first

**Shall it follow ExtJS?** In its words and its scope: cartesian charts and polar ones, axes, series, a legend, markers. Not in how it is built, since ExtJS draws on a canvas through a layer of its own, which 3.2
excludes and which neither a server nor Remote can show; and no line of it, since its licence is not this library's.

**Is a chart in Remote live?** It is a component like a table. What fills its `Property` makes it live, and the browser gets what has changed.

## The first stage

| Package | Content | Its check |
|---|---|---|
| AP1 | SVG's elements in `scala-ee-ui-browser` | a node is SVG's in three browsers, also after hydration |
| AP2 | `scala-ee-ui-charts`: scales, ticks, texts, paths, thinning | the same texts on the JVM and Node.js, compared with a corpus from elsewhere; B-UI16 |
| AP3 | `scala-ee-ui-browser-charts`, `Chart.css`, a page of the site | one markup on both platforms; the layout in three browsers; B-UI11, B-UI15 |
| AP4 | `scala-ee-remote`: SVG in the browser's program, its tests, its sample | the same chart on a server; B-UI12 to B-UI14 |
| AP5 | `scala-ee-docs`: the guide, its live examples, colours for the four designs | 3:1 against the surfaces; eight pictures; the site's own checks |
| AP6 | The architecture of both repositories, the change logs, the report | |

## Later stages

Each waits for the owner's word, and none is begun. Where the first stage leaves room for them is in ARCHITECTURE 12.10 and in the report, section 5.

| Stage | Content |
|---|---|
| 2 | Bars on top of each other and lying ones, areas, points, a second y axis |
| 3 | Pies and rings, in a chart without axes |
| 4 | Diagrams, if that means pictures of nodes and edges, with a layout of their own |
| 5 | Parts to zoom into, and sources that add many points a second |
