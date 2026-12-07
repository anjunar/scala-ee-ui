package app.components

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.classes
import com.anjunar.scalaee.ui.dsl.DslLayer.{child, render, renderInto}
import com.anjunar.scalaee.ui.html.EventDsl.onClick
import com.anjunar.scalaee.ui.html.Button.button
import com.anjunar.scalaee.ui.html.Div
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.Heading
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.html.VBox.vbox
import com.anjunar.scalaee.property.{Property, ReadOnlyProperty}
import com.anjunar.scalaee.ui.i18n.RuntimeMessage
import org.scalajs.dom

import scala.annotation.targetName
import scala.concurrent.ExecutionContext.Implicits.global
import scala.scalajs.js.JSConverters.*
import scala.util.{Failure, Success}
import com.anjunar.scalaee.ui.browser.Rendering

object Showcase {

  def showcasePage(
      title: String,
      subtitle: String
  )(content: AbstractComponent ?=> Unit)(using AbstractComponent): Unit =
    showcasePage(Property(title), Property(subtitle))(content)

  def showcasePage(
      title: RuntimeMessage,
      subtitle: RuntimeMessage
  )(
      content: AbstractComponent ?=> Unit
  )(using parent: AbstractComponent): Unit = {
    var contentHost: Div = null

    vbox {
      classes = Seq("showcase-page")

      vbox {
        classes = Seq("showcase-page__header")
        div { classes = Seq("showcase-page__eyebrow"); text("Scala EE UI") {} }
        child(new Heading(1)) { classes = Seq("showcase-page__title"); text(title) {} }
        div { classes = Seq("showcase-page__subtitle"); text(subtitle) {} }
      }

      contentHost = div {
        classes = Seq("showcase-page__content")
      }
    }

    renderInto(contentHost) {
      content
    }
  }

  def showcasePage(
      title: ReadOnlyProperty[String],
      subtitle: ReadOnlyProperty[String]
  )(content: AbstractComponent ?=> Unit)(using AbstractComponent): Unit =
    renderShowcasePage(title, subtitle)(content)

  def sectionIntro(
      kicker: String,
      title: String,
      body: String
  )(using AbstractComponent): Unit =
    sectionIntro(Property(kicker), Property(title), Property(body))

  def sectionIntro(
      kicker: RuntimeMessage,
      title: RuntimeMessage,
      body: RuntimeMessage
  )(using AbstractComponent): Unit = {
    vbox {
      classes = Seq("showcase-section-intro")
      div { classes = Seq("showcase-section-intro__kicker"); text(kicker) {} }
      div { classes = Seq("showcase-section-intro__title"); text(title) {} }
      div { classes = Seq("showcase-section-intro__body"); text(body) {} }
    }
  }

  def sectionIntro(
      kicker: ReadOnlyProperty[String],
      title: ReadOnlyProperty[String],
      body: ReadOnlyProperty[String]
  )(using AbstractComponent): Unit = {
    vbox {
      classes = Seq("showcase-section-intro")
      div { classes = Seq("showcase-section-intro__kicker"); text(kicker) {} }
      div { classes = Seq("showcase-section-intro__title"); text(title) {} }
      div { classes = Seq("showcase-section-intro__body"); text(body) {} }
    }
  }

  def metricStrip(items: (String, String)*)(using AbstractComponent): Unit = {
    div {
      classes = Seq("showcase-metric-strip")

      items.foreach { case (value, label) =>
        vbox {
          classes = Seq("showcase-metric")
          div { classes = Seq("showcase-metric__value"); text(value) {} }
          div { classes = Seq("showcase-metric__label"); text(label) {} }
        }
      }
    }
  }

  @targetName("metricStripMessages")
  def metricStrip(
      items: (RuntimeMessage, RuntimeMessage)*
  )(using AbstractComponent): Unit = {
    div {
      classes = Seq("showcase-metric-strip")

      items.foreach { case (value, label) =>
        vbox {
          classes = Seq("showcase-metric")
          div { classes = Seq("showcase-metric__value"); text(value) {} }
          div { classes = Seq("showcase-metric__label"); text(label) {} }
        }
      }
    }
  }

  def insightGrid(items: (String, String, String)*)(using AbstractComponent): Unit = {
    div {
      classes = Seq("showcase-insight-grid")

      items.zipWithIndex.foreach { case ((label, title, body), index) =>
        vbox {
          classes = Seq("showcase-insight", s"showcase-insight--${index % 3}")
          div { classes = Seq("showcase-insight__label"); text(label) {} }
          div { classes = Seq("showcase-insight__title"); text(title) {} }
          div { classes = Seq("showcase-insight__body"); text(body) {} }
        }
      }
    }
  }

  @targetName("insightGridMessages")
  def insightGrid(items: (RuntimeMessage, RuntimeMessage, RuntimeMessage)*)(using AbstractComponent): Unit = {
    div {
      classes = Seq("showcase-insight-grid")

      items.zipWithIndex.foreach { case ((label, title, body), index) =>
        vbox {
          classes = Seq("showcase-insight", s"showcase-insight--${index % 3}")
          div { classes = Seq("showcase-insight__label"); text(label) {} }
          div { classes = Seq("showcase-insight__title"); text(title) {} }
          div { classes = Seq("showcase-insight__body"); text(body) {} }
        }
      }
    }
  }

  def noteBlock(title: RuntimeMessage, body: RuntimeMessage)(using AbstractComponent): Unit = {
    vbox {
      classes = Seq("showcase-note")
      div { classes = Seq("showcase-note__title"); text(title) {} }
      div { classes = Seq("showcase-note__body"); text(body) {} }
    }
  }

  def patternList(title: RuntimeMessage, items: RuntimeMessage*)(using AbstractComponent): Unit = {
    vbox {
      classes = Seq("showcase-pattern-list")
      div { classes = Seq("showcase-pattern-list__title"); text(title) {} }
      div {
        classes = Seq("showcase-pattern-list__items")
        items.foreach { item =>
          div { classes = Seq("showcase-pattern-list__item"); text(item) {} }
        }
      }
    }
  }

  def componentShowcase(
      title: String,
      summary: String = ""
  )(content: AbstractComponent ?=> Unit)(using AbstractComponent): Unit =
    renderComponentShowcase(Property(title), Option.when(summary.nonEmpty)(Property(summary)))(
      content
    )

  def componentShowcase(
      title: RuntimeMessage,
      summary: RuntimeMessage
  )(
      content: AbstractComponent ?=> Unit
  )(using parent: AbstractComponent): Unit = {
    var contentHost: Div = null

    vbox {
      classes = Seq("component-showcase")

      vbox {
        classes = Seq("component-showcase__header")
        div { classes = Seq("component-showcase__title"); text(title) {} }
        div { classes = Seq("component-showcase__summary"); text(summary) {} }
      }

      contentHost = div {
        classes = Seq("component-showcase__render")
      }
    }

    renderInto(contentHost) {
      content
    }
  }

  def apiSection(
      title: String,
      summary: String = ""
  )(content: AbstractComponent ?=> Unit)(using AbstractComponent): Unit =
    renderApiSection(Property(title), Option.when(summary.nonEmpty)(Property(summary)))(content)

  def apiSection(
      title: RuntimeMessage,
      summary: RuntimeMessage
  )(
      content: AbstractComponent ?=> Unit
  )(using parent: AbstractComponent): Unit = {
    var contentHost: Div = null

    vbox {
      classes = Seq("api-section")

      vbox {
        classes = Seq("api-section__header")
        div { classes = Seq("api-section__title"); text(title) {} }
        div { classes = Seq("api-section__summary"); text(summary) {} }
      }

      contentHost = div {
        classes = Seq("api-section__content")
      }
    }

    renderInto(contentHost) {
      content
    }
  }

  def codeBlock(language: String, code: String)(using AbstractComponent): Unit = {
    val copyLabel = Property("Copy")

    vbox {
      classes = Seq("code-block")
      div {
        classes = Seq("code-block__header")
        div { classes = Seq("code-block__lang"); text(language) {} }
        button(copyLabel) {
          classes = Seq("code-block__copy")
          onClick { _ =>
            if (Rendering.isBrowser) {
              try {
                dom.window.navigator.clipboard.writeText(code).toFuture.onComplete {
                  case Success(_) => copyLabel.set("Copied")
                  case Failure(_) => copyLabel.set("Copy failed")
                }
              } catch {
                case _: Throwable => copyLabel.set("Copy failed")
              }
            }
          }
        }
      }
      div { classes = Seq("code-block__content"); text(code) {} }
    }
  }

  def stateChip(label: String, modifier: String)(using AbstractComponent): Unit = {
    div {
      classes = Seq("app-state-chip", s"is-$modifier")
      text(label) {}
    }
  }

  private def renderShowcasePage(
      title: ReadOnlyProperty[String],
      subtitle: ReadOnlyProperty[String]
  )(
      content: AbstractComponent ?=> Unit
  )(using parent: AbstractComponent): Unit = {
    var contentHost: Div = null

    vbox {
      classes = Seq("showcase-page")

      vbox {
        classes = Seq("showcase-page__header")
        div { classes = Seq("showcase-page__eyebrow"); text("Scala EE UI") {} }
        child(new Heading(1)) { classes = Seq("showcase-page__title"); text(title) {} }
        div { classes = Seq("showcase-page__subtitle"); text(subtitle) {} }
      }

      contentHost = div {
        classes = Seq("showcase-page__content")
      }
    }

    renderInto(contentHost) {
      content
    }
  }

  private def renderComponentShowcase(
      title: ReadOnlyProperty[String],
      summary: Option[ReadOnlyProperty[String]]
  )(
      content: AbstractComponent ?=> Unit
  )(using parent: AbstractComponent): Unit = {
    var contentHost: Div = null

    vbox {
      classes = Seq("component-showcase")

      vbox {
        classes = Seq("component-showcase__header")
        div { classes = Seq("component-showcase__title"); text(title) {} }
        summary.foreach { value =>
          div { classes = Seq("component-showcase__summary"); text(value) {} }
        }
      }

      contentHost = div {
        classes = Seq("component-showcase__render")
      }
    }

    renderInto(contentHost) {
      content
    }
  }

  private def renderApiSection(
      title: ReadOnlyProperty[String],
      summary: Option[ReadOnlyProperty[String]]
  )(
      content: AbstractComponent ?=> Unit
  )(using parent: AbstractComponent): Unit = {
    var contentHost: Div = null

    vbox {
      classes = Seq("api-section")

      vbox {
        classes = Seq("api-section__header")
        div { classes = Seq("api-section__title"); text(title) {} }
        summary.foreach { value =>
          div { classes = Seq("api-section__summary"); text(value) {} }
        }
      }

      contentHost = div {
        classes = Seq("api-section__content")
      }
    }

    renderInto(contentHost) {
      content
    }
  }
}
