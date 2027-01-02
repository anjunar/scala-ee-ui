package app.i18n

import app.i18n.TranslationSupport.de
import com.anjunar.scalaee.ui.i18n.{CatalogEntry, i18n}

object ChartPageTranslations {
  val entries: Seq[CatalogEntry] = Seq(
    de(i18n"Charts", "Charts"),
    de(i18n"Lines and bars that follow their data", "Linien und Balken, die ihren Daten folgen"),
    de(
      i18n"Lines, bars, or both, on the server and in the browser.",
      "Linien, Balken oder beides, auf dem Server und im Browser."
    ),
    de(
      i18n"A chart follows its rows like any other part of the page.",
      "Ein Chart folgt seinen Zeilen wie jeder andere Teil der Seite."
    ),
    de(
      i18n"The drawing is SVG, the texts are HTML, and the browser lays both out. The server sends the finished chart, and its tooltips work before any JavaScript runs.",
      "Die Zeichnung ist SVG, die Texte sind HTML, und der Browser ordnet beides an. Der Server schickt das fertige Chart, und seine Tooltips gehen, bevor JavaScript läuft."
    ),
    de(i18n"Bars and a line", "Balken und eine Linie"),
    de(
      i18n"Each month has its bar, and the plan goes over them. A hidden series leaves its colour and its place to nobody.",
      "Jeder Monat hat seinen Balken, und der Plan geht darüber. Eine ausgeblendete Reihe überlässt ihre Farbe und ihren Platz keiner anderen."
    ),
    de(i18n"Bars alone", "Nur Balken"),
    de(
      i18n"Two series side by side, with losses below the zero line. Choose a region by a click or with Tab and Enter.",
      "Zwei Reihen nebeneinander, mit Verlusten unter der Nulllinie. Eine Region lässt sich mit einem Klick oder mit Tab und Enter wählen."
    ),
    de(i18n"Lines alone", "Nur Linien"),
    de(
      i18n"A date has its place on a line of time. Where the counter failed the line is broken, for nobody knows the values there.",
      "Ein Datum hat seinen Platz auf einer Zeitachse. Wo der Zähler ausgefallen ist, ist die Linie unterbrochen, denn die Werte dort kennt niemand."
    ),
    de(i18n"Live", "Live"),
    de(
      i18n"A new value every second, and the oldest one goes. Only what has changed is written.",
      "Jede Sekunde ein neuer Wert, und der älteste geht. Geschrieben wird nur, was sich geändert hat."
    ),
    de(
      i18n"The rows are a property of the application. The type of the x values decides what the axis is.",
      "Die Zeilen sind eine Property der Anwendung. Der Typ der x-Werte entscheidet, was die Achse ist."
    ),
    de(i18n"Revenue and plan by month", "Umsatz und Plan nach Monat"),
    de(i18n"Thousand euros", "Tausend Euro"),
    de(i18n"Revenue", "Umsatz"),
    de(i18n"Plan", "Plan"),
    de(i18n"Hide revenue", "Umsatz ausblenden"),
    de(i18n"Show revenue", "Umsatz zeigen"),
    de(i18n"Results by region, in percent", "Ergebnisse nach Region, in Prozent"),
    de(i18n"Visitors and orders by day", "Besuche und Bestellungen nach Tag"),
    de(i18n"Visitors", "Besuche"),
    de(i18n"Orders", "Bestellungen"),
    de(i18n"Load of a server, in percent", "Auslastung eines Servers, in Prozent"),
    de(i18n"Seconds", "Sekunden"),
    de(i18n"Processor", "Prozessor"),
    de(i18n"Memory", "Speicher"),
    de(i18n"Start", "Start"),
    de(i18n"Stop", "Stopp"),
    de(i18n"One value per second", "Ein Wert pro Sekunde")
  )
}
