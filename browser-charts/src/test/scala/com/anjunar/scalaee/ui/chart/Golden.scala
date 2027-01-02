package com.anjunar.scalaee.ui.chart

/** The markup of [[Sales.chart]], written once by Node.js. The same text on the JVM and in every later version is what the
  * hydration of a page from a server and the budget B-UI11 rely on; a change of it is one of the chart.
  */
object Golden:
  val months: String = List(
    """<figure class="ui-chart ui-chart--cartesian">""",
    """<figcaption class="ui-chart-caption">Revenue and plan by month</figcaption>""",
    """<p class="ui-chart-summary">Revenue, Plan. From Jan to Dec, between 0 and 200.</p>""",
    """<div class="ui-chart-title-y">EUR</div>""",
    """<div class="ui-chart-axis ui-chart-axis--y" aria-hidden="true" style="grid-template-rows: 0fr repeat(4,250fr) 0fr">""",
    """<span class="ui-chart-tick">200</span>""",
    """<span class="ui-chart-tick">150</span>""",
    """<span class="ui-chart-tick">100</span>""",
    """<span class="ui-chart-tick">50</span>""",
    """<span class="ui-chart-tick">0</span></div>""",
    """<div class="ui-chart-plot">""",
    """<svg class="ui-chart-canvas" width="100%" height="100%" aria-hidden="true">""",
    """<svg viewBox="0 0 1000 1000" preserveAspectRatio="none" overflow="visible" fill="none" stroke="currentColor">""",
    """<path class="ui-chart-grid" d="M0 1000H1000M0 750H1000M0 500H1000M0 250H1000M0 0H1000" vector-effect="non-scaling-stroke"></path></svg>""",
    """<g class="ui-chart-series ui-chart-bars ui-chart-s1" color="#0072B2" fill="currentColor">""",
    """<rect class="ui-chart-bar" x="0.83%" y="59%" width="6.67%" height="41%"></rect>""",
    """<rect class="ui-chart-bar" x="9.17%" y="52.5%" width="6.67%" height="47.5%"></rect>""",
    """<rect class="ui-chart-bar" x="17.5%" y="40%" width="6.67%" height="60%"></rect>""",
    """<rect class="ui-chart-bar" x="25.83%" y="45%" width="6.67%" height="55%"></rect>""",
    """<rect class="ui-chart-bar" x="34.17%" y="33%" width="6.67%" height="67%"></rect>""",
    """<rect class="ui-chart-bar" x="42.5%" y="24.5%" width="6.67%" height="75.5%"></rect>""",
    """<rect class="ui-chart-bar" x="50.83%" y="27%" width="6.67%" height="73%"></rect>""",
    """<rect class="ui-chart-bar" x="59.17%" y="36%" width="6.67%" height="64%"></rect>""",
    """<rect class="ui-chart-bar" x="67.5%" y="20%" width="6.67%" height="80%"></rect>""",
    """<rect class="ui-chart-bar" x="75.83%" y="14%" width="6.67%" height="86%"></rect>""",
    """<rect class="ui-chart-bar" x="84.17%" y="21%" width="6.67%" height="79%"></rect>""",
    """<rect class="ui-chart-bar" x="92.5%" y="5%" width="6.67%" height="95%"></rect></g>""",
    """<svg class="ui-chart-series ui-chart-line ui-chart-s2" color="#D55E00" viewBox="0 0 1000 1000" preserveAspectRatio="none" overflow="visible" fill="none" stroke="currentColor">""",
    """<path class="ui-chart-line-path" d="M41.7 550L125 500L208.3 450L291.7 400L375 350L458.3 300L541.7 250L625 250L708.3 200L791.7 175L875 150L958.3 100" vector-effect="non-scaling-stroke" stroke-width="2" stroke-linejoin="round" stroke-linecap="round"></path>""",
    """<path class="ui-chart-line-dots" d="M41.7 550h0M125 500h0M208.3 450h0M291.7 400h0M375 350h0M458.3 300h0M541.7 250h0M625 250h0M708.3 200h0M791.7 175h0M875 150h0M958.3 100h0" vector-effect="non-scaling-stroke" stroke-width="7" stroke-linecap="round"></path></svg></svg>""",
    """<div class="ui-chart-slots" style="grid-template-columns: repeat(12,1fr)">""",
    """<div class="ui-chart-slot ui-chart-slot--start" tabindex="0" role="img" aria-label="Jan: Revenue 82, Plan 90" data-tip="Jan
Revenue 82
Plan 90"></div>""",
    """<div class="ui-chart-slot ui-chart-slot--start" tabindex="-1" role="img" aria-label="Feb: Revenue 95, Plan 100" data-tip="Feb
Revenue 95
Plan 100"></div>""",
    """<div class="ui-chart-slot ui-chart-slot--start" tabindex="-1" role="img" aria-label="Mar: Revenue 120, Plan 110" data-tip="Mar
Revenue 120
Plan 110"></div>""",
    """<div class="ui-chart-slot" tabindex="-1" role="img" aria-label="Apr: Revenue 110, Plan 120" data-tip="Apr
Revenue 110
Plan 120"></div>""",
    """<div class="ui-chart-slot" tabindex="-1" role="img" aria-label="May: Revenue 134, Plan 130" data-tip="May
Revenue 134
Plan 130"></div>""",
    """<div class="ui-chart-slot" tabindex="-1" role="img" aria-label="Jun: Revenue 151, Plan 140" data-tip="Jun
Revenue 151
Plan 140"></div>""",
    """<div class="ui-chart-slot" tabindex="-1" role="img" aria-label="Jul: Revenue 146, Plan 150" data-tip="Jul
Revenue 146
Plan 150"></div>""",
    """<div class="ui-chart-slot" tabindex="-1" role="img" aria-label="Aug: Revenue 128, Plan 150" data-tip="Aug
Revenue 128
Plan 150"></div>""",
    """<div class="ui-chart-slot" tabindex="-1" role="img" aria-label="Sep: Revenue 160, Plan 160" data-tip="Sep
Revenue 160
Plan 160"></div>""",
    """<div class="ui-chart-slot ui-chart-slot--end" tabindex="-1" role="img" aria-label="Oct: Revenue 172, Plan 165" data-tip="Oct
Revenue 172
Plan 165"></div>""",
    """<div class="ui-chart-slot ui-chart-slot--end" tabindex="-1" role="img" aria-label="Nov: Revenue 158, Plan 170" data-tip="Nov
Revenue 158
Plan 170"></div>""",
    """<div class="ui-chart-slot ui-chart-slot--end" tabindex="-1" role="img" aria-label="Dec: Revenue 190, Plan 180" data-tip="Dec
Revenue 190
Plan 180"></div></div></div>""",
    """<div class="ui-chart-axis ui-chart-axis--x" aria-hidden="true">""",
    """<div class="ui-chart-fit" style="font-size: 3.24em">""",
    """<div class="ui-chart-ticks" style="font-size: 0.30864em; grid-template-columns: 1fr repeat(11,2fr) 1fr">""",
    """<span class="ui-chart-tick">Jan</span>""",
    """<span class="ui-chart-tick">Feb</span>""",
    """<span class="ui-chart-tick">Mar</span>""",
    """<span class="ui-chart-tick">Apr</span>""",
    """<span class="ui-chart-tick">May</span>""",
    """<span class="ui-chart-tick">Jun</span>""",
    """<span class="ui-chart-tick">Jul</span>""",
    """<span class="ui-chart-tick">Aug</span>""",
    """<span class="ui-chart-tick">Sep</span>""",
    """<span class="ui-chart-tick">Oct</span>""",
    """<span class="ui-chart-tick">Nov</span>""",
    """<span class="ui-chart-tick">Dec</span></div></div></div>""",
    """<ul class="ui-chart-legend">""",
    """<li class="ui-chart-legend-item">""",
    """<svg width="14" height="10" aria-hidden="true" class="ui-chart-swatch ui-chart-s1" color="#0072B2">""",
    """<rect class="ui-chart-bar" x="2" width="10" height="10" fill="currentColor"></rect></svg>Revenue</li>""",
    """<li class="ui-chart-legend-item">""",
    """<svg width="14" height="10" aria-hidden="true" class="ui-chart-swatch ui-chart-s2" color="#D55E00">""",
    """<path class="ui-chart-line-path" d="M1 5H13" stroke="currentColor" stroke-width="2" stroke-linecap="round"></path></svg>Plan</li></ul></figure>"""
  ).mkString
