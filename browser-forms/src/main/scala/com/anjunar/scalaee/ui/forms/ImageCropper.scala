package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.ClassDsl.{addClass, classIf, classes}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.html.EventDsl.{on, onClick}
import com.anjunar.scalaee.ui.html.StyleDsl.*
import com.anjunar.scalaee.ui.i18n.{I18n, RuntimeMessage}
import com.anjunar.scalaee.ui.html.Button.{button, buttonType}
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.HBox.hbox
import com.anjunar.scalaee.ui.html.Image.{alt, image, src}
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.browser.DomHostElement
import com.anjunar.scalaee.property.{Equality, Subscriptions, Subscription, ListProperty, Property, ReadOnlyProperty, computed}
import com.anjunar.scalaee.ui.text.TextValue
import com.anjunar.scalaee.property.path.PropertyPath
import com.anjunar.scalaee.reflection.TypeToken
import com.anjunar.scalaee.ui.viewport.Viewport
import org.scalajs.dom
import org.scalajs.dom.{CanvasRenderingContext2D, File, FileReader, HTMLCanvasElement, HTMLImageElement, HTMLInputElement, PointerEvent}

import scala.math.{abs, max, min}
import scala.scalajs.js
import scala.util.control.NonFatal

final class ImageCropper private (
    val name: String,
    val standalone: Boolean,
    configure: ImageCropper ?=> Unit
) extends ElementComponent,
      FieldControl[Media],
      Placeholder {

  import ImageCropper.*

  override val tagName: String = "div"

  val value: Property[Media]                        = Property(null)
  def valueToken: Option[TypeToken[Media]]                  = Some(ImageCropper.mediaToken)
  // 1.x cleared it with `setAlways(null)`, which notified also when it was null already (Prop. 2.2).
  val committedValueProperty: Property[Media]       = Property(null, Equality.never)
  val sourceProperty: Property[Media]               = Property(null)
  val fileProperty: Property[File]                  = Property(null)

  private val placeholderProperty   = Property("")
  private val previewSourceProperty = Property("")
  private val windowTitleProperty   = Property("Crop image")

  private var aspectRatioValue: Option[Double]  = None
  private var previewMaxWidthValue: Int         = 480
  private var previewMaxHeightValue: Int        = 360
  private var outputTypeValue: String           = "image/png"
  private var outputQualityValue: Double        = 0.92
  private var outputMaxWidthValue: Option[Int]  = None
  private var outputMaxHeightValue: Option[Int] = None
  private var thumbnailMaxWidthValue: Int       = 160
  private var thumbnailMaxHeightValue: Int      = 160

  private var fileInput: ImageCropperFileInput          = null
  private var previewBinding: Subscription                = Subscription.empty
  private var activeReader: Subscription                  = Subscription.empty
  private var activeSession: ImageCropperDialog.Session = null
  private var sourceFollowsValue: Subscription          = Subscription.empty

  override def compose(): Unit = {
    configure(using this)

    render(this) {
      addClass("image-cropper-field")
      addClass("image-cropper")
      setAttribute("name", name)
      setAttribute("tabindex", "0")
      setAttribute("role", "group")

      own(editableProperty.observe { editable =>
        setAttribute("aria-disabled", (!editable).toString)
        Option(fileInput).foreach(_.setDisabled(!editable))
      })

      on("focus")(_ => focusedProperty.set(true))
      on("blur")(_ => focusedProperty.set(false))

      hbox {
        classes = Seq("toolbar")
        style {
          gap = "10px"
          alignItems = "center"
        }

        fileInput = ImageCropperFileInput.fileInput {
          on("change")(_ => onFileChange())
        }
        fileInput.setDisabled(!editableProperty.get)

        button(valueProperty.map(value => if (value == null) "Choose image" else "Replace image")) {
          buttonType("button")
          style {
            display = editableProperty.map(if (_) "" else "none")
          }
          onClick { _ =>
            if (editableProperty.get) Option(fileInput).foreach(_.click())
          }
        }

        button("Crop") {
          buttonType("button")
          style {
            display = computed {
              val editable = editableProperty()
              if (editable && hasImageData(sourceProperty())) "" else "none"
            }
          }
          onClick { _ =>
            if (editableProperty.get) currentSource().foreach(source => openCropWindow(source))
          }
        }

        button("Clear") {
          buttonType("button")
          style {
            display = computed {
              val editable = editableProperty()
              if (editable && valueProperty() != null) "" else "none"
            }
          }
          onClick { _ =>
            if (editableProperty.get) {
              dirtyProperty.set(true)
              clear()
            }
          }
        }
      }

      div {
        classes = Seq("image-cropper__preview")
        style {
          flex = "1 1 auto"
          width = "100%"
          minWidth = "0"
          minHeight = "0"
          display = "flex"
          alignItems = "center"
          justifyContent = "center"
          position = "relative"
          overflow = "hidden"
          border = "1px solid var(--aj-surface-muted)"
          borderRadius = "6px"
          background = "var(--aj-canvas)"
        }

        image {
          classes = Seq("preview")
          src = previewSourceProperty
          alt = placeholderProperty
          style {
            display = previewSourceProperty.map(source => if (source.nonEmpty) "" else "none")
            width = "100%"
            height = "100%"
            minWidth = "0"
            minHeight = "0"
            border = "0"
            borderRadius = "0"
            objectFit = "cover"
          }
        }

        div {
          classes = Seq("image-cropper__placeholder")
          style {
            display = previewSourceProperty.map(source => if (source.isEmpty) "flex" else "none")
            width = "100%"
            height = "100%"
            alignItems = "center"
            justifyContent = "center"
            textAlign = "center"
            padding = "16px"
            color = "var(--aj-ink-muted)"
          }
          text(placeholderProperty.map(placeholderText)) {}
        }
      }

      // A value assigned from outside is also the image to crop from; a crop result is not,
      // or a second crop would start from the already cut-down image. 1.x hid the crop's write with
      // a flag, which a click outlives (its handler runs in a batch); the crop skips this listener's
      // delivery instead (Prop. 10.4), and the preview and the validation have a listener of their own.
      sourceFollowsValue = own(valueProperty.observe(value => sourceProperty.set(value)))
      own(valueProperty.observe(bindPreview))
      observeChecks()
      own(Subscription.onClose {
        activeReader.close()
        previewBinding.close()
        Option(activeSession).foreach { session =>
          session.closed = true
          activeSession = null
          closeCropWindow(session)
        }
      })

      Fields.register(this, standalone)
    }
  }

  override protected def setPlaceholder(value: String): Unit =
    placeholderProperty.set(Option(value).getOrElse(""))

  def openEditor(): Option[Viewport.WindowConf] =
    if (!editableProperty.get) None
    else currentSource().map(source => openCropWindow(source))

  def clear(): Unit = {
    Option(activeSession).foreach(cancelCropSession)
    Option(fileInput).foreach(_.value_=(""))
    fileProperty.set(null)
    sourceProperty.set(null)
    valueProperty.set(null)
    committedValueProperty.set(null)
  }

  private def onFileChange(): Unit = {
    if (!editableProperty.get || fileInput == null) return

    val selectedFile = fileInput.files.flatMap(files => Option(files.item(0))).orNull
    fileProperty.set(selectedFile)

    // One read at a time: a new pick supersedes a read still in flight, and a finished read
    // releases its listener instead of holding it for the life of the control.
    activeReader.close()
    if (selectedFile != null) {
      val reader                                     = new FileReader()
      var subscription: Subscription                   = Subscription.empty
      val loadListener: js.Function1[dom.Event, Any] = _ => {
        subscription.close()
        if (activeReader eq subscription) activeReader = Subscription.empty
        if (editableProperty.get) {
          Option(reader.result)
            .map(_.toString.trim)
            .filter(_.nonEmpty)
            .foreach { encoded =>
              val previousValue  = valueProperty.get
              val previousSource = sourceProperty.get
              val previousDirty  = dirtyProperty.get
              val media          = mediaFromFile(selectedFile, encoded)
              dirtyProperty.set(true)
              sourceProperty.set(media)
              valueProperty.set(media)
              openCropWindow(media, previousValue, previousDirty, previousSource)
            }
        }
      }

      reader.addEventListener("load", loadListener)
      subscription = Subscription.onClose {
        reader.removeEventListener("load", loadListener)
        if (reader.readyState == FileReader.LOADING) reader.abort()
      }
      activeReader = subscription
      reader.readAsDataURL(selectedFile)
    }
  }

  private def currentSource(): Option[Media] =
    Option(sourceProperty.get).filter(hasImageData)

  private[forms] def activeCropSession: Option[ImageCropperDialog.Session] =
    Option(activeSession).filterNot(_.closed)

  private def openCropWindow(
      source: Media,
      initialValue: Media = valueProperty.get,
      initialDirty: Boolean = dirtyProperty.get,
      initialSource: Media = sourceProperty.get
  ): Viewport.WindowConf = {
    Option(activeSession).filterNot(_.closed) match {
      case Some(current) =>
        Viewport.touchWindow(current.windowConf)
        current.windowConf
      case None =>
        val session = ImageCropperDialog.Session(
          initialValue = initialValue,
          initialDirty = initialDirty,
          initialSource = initialSource
        )
        val width  = max(520, positive(previewMaxWidthValue, 480) + 40)
        val height = max(460, positive(previewMaxHeightValue, 360) + 100)
        val conf   = new Viewport.WindowConf(
          body = {
            ImageCropperDialog.dialog(this, source, session)
          },
          widthPx = width,
          heightPx = height,
          onClose = Some(_ => cancelCropSession(session))
        )
        conf.title = windowTitleProperty.get
        session.windowConf = conf
        activeSession = session
        Viewport.addWindow(conf)(using this)
    }
  }

  /** The dialog's live result while the session is open: shown as the value, never the source. */
  private[forms] def previewCrop(session: ImageCropperDialog.Session, media: Media): Unit =
    if (media != null && !session.closed) setCroppedValue(media)

  private[forms] def applyCropSession(
      session: ImageCropperDialog.Session,
      media: Media
  ): Unit =
    if (media != null && !session.closed) {
      session.applied = true
      session.closed = true
      activeSession = null
      dirtyProperty.set(true)
      setCroppedValue(media)
      committedValueProperty.set(media)
      closeCropWindow(session)
    }

  private[forms] def cancelCropSession(session: ImageCropperDialog.Session): Unit =
    if (!session.closed) {
      session.closed = true
      if (activeSession eq session) activeSession = null
      if (!session.applied) {
        Option(fileInput).foreach(_.value_=(""))
        fileProperty.set(null)
        setCroppedValue(session.initialValue)
        sourceProperty.set(session.initialSource)
        dirtyProperty.set(session.initialDirty)
      }
    }

  private def setCroppedValue(media: Media): Unit = {
    Property.batch {
      valueProperty.set(media)
      sourceFollowsValue.skipPending()
    }
  }

  private[forms] def closeCropWindow(session: ImageCropperDialog.Session): Unit =
    Option(session.windowConf).foreach(Viewport.closeWindow)

  private def mediaFromFile(file: File, dataUrl: String): Media = {
    val fileName    = Option(file.name).getOrElse("")
    val contentType = Option(file.`type`)
      .map(_.trim)
      .filter(_.nonEmpty)
      .orElse(mimeTypeFromDataUrl(dataUrl))
      .getOrElse(normalizedOutputType)
    val data = base64FromDataUrl(dataUrl).getOrElse(dataUrl)

    new Media(
      name = Property(fileName),
      contentType = Property(contentType),
      data = Property(data),
      thumbnail = Property(
        new Thumbnail(
          name = Property(fileName),
          contentType = Property(contentType),
          data = Property("")
        )
      )
    )
  }

  private def bindPreview(media: Media): Unit = {
    previewBinding.close()
    val binding = new Subscriptions()
    previewBinding = binding
    var thumbnailBinding: Subscription = Subscription.empty
    binding += Subscription.onClose(thumbnailBinding.close())

    def update(): Unit = previewSourceProperty.set(previewSource(media).getOrElse(""))
    def bindThumbnail(thumbnail: Thumbnail): Unit = {
      thumbnailBinding.close()
      val nested = new Subscriptions()
      thumbnailBinding = nested
      if (thumbnail != null) {
        nested += thumbnail.contentType.observe(_ => update())
        nested += thumbnail.data.observe(_ => update())
      }
    }

    if (media == null) update()
    else {
      binding += media.contentType.observe(_ => update())
      binding += media.data.observe(_ => update())
      binding += media.thumbnail.observe { thumbnail =>
        bindThumbnail(thumbnail)
        update()
      }
    }
  }

  private def previewSource(media: Media): Option[String] =
    Option(media).flatMap { value =>
      Option(value.thumbnail.get)
        .flatMap { thumbnail =>
          toDataUrl(thumbnail.contentType.get, thumbnail.data.get)
        }
        .orElse(toDataUrl(value.contentType.get, value.data.get))
    }

  private def placeholderText(value: String): String =
    Option(value).map(_.trim).filter(_.nonEmpty).getOrElse("No image selected")

  private[forms] def normalizedAspectRatio: Option[Double] =
    aspectRatioValue.filter(value => value > 0.0 && value.isFinite)

  private[forms] def previewMaxWidth: Int         = positive(previewMaxWidthValue, 480)
  private[forms] def previewMaxHeight: Int        = positive(previewMaxHeightValue, 360)
  private[forms] def outputMaxWidth: Option[Int]  = outputMaxWidthValue.filter(_ > 0)
  private[forms] def outputMaxHeight: Option[Int] = outputMaxHeightValue.filter(_ > 0)
  private[forms] def thumbnailMaxWidth: Int       = positive(thumbnailMaxWidthValue, 160)
  private[forms] def thumbnailMaxHeight: Int      = positive(thumbnailMaxHeightValue, 160)
  private[forms] def normalizedOutputType: String =
    Option(outputTypeValue).map(_.trim).filter(_.nonEmpty).getOrElse("image/png")
  private[forms] def normalizedOutputQuality: Double =
    outputQualityValue.max(0.0).min(1.0)

  private def bindWindowTitle(value: ReadOnlyProperty[String]): Unit = {
    windowTitleProperty.set(Option(value.get).getOrElse(""))
    own(value.observe(next => windowTitleProperty.set(Option(next).getOrElse(""))))
  }
}

object ImageCropper {
  export Editable.{editable, editable_=, editableProperty}
  export Placeholder.{placeholder, placeholder_=}

  private[forms] val mediaToken: TypeToken[Media] = summon[TypeToken[Media]]

  /** A check of the image data (D11): `errorMessage` where `predicate` rejects the data URL, an empty one included. */
  object ImageValidator {
    def apply(errorMessage: String)(predicate: String => Boolean): Check[Media] =
      Check[Media](I18n.literal(errorMessage)) { media =>
        !predicate(Option(media).flatMap(m => Option(m.data.get)).getOrElse(""))
      }
  }

  /** An image cropper bound to the model's `Media` member that `selector` names (2.0, 7.2; D4). */
  inline def imageCropper[M](using form: Formular[M])(inline selector: M => ReadOnlyProperty[Media])(
      body: ImageCropper ?=> Unit
  )(using parent: AbstractComponent): ImageCropper =
    bound(FieldBinding.path(PropertyPath[M](selector)(using Fields.token(form)), Converter.identityInstance[Media]), false)(
      body
    )

  /** An image cropper bound by name to a `Media` holder (D5). */
  def imageCropper(
      name: String,
      standalone: Boolean = false
  )(body: ImageCropper ?=> Unit = {})(using AbstractComponent): ImageCropper =
    bound(FieldBinding.byName(name), standalone)(body)

  private[forms] def bound(binding: FieldBinding, standalone: Boolean)(body: ImageCropper ?=> Unit)(using
      AbstractComponent
  ): ImageCropper = {
    val control = new ImageCropper(binding.name, standalone, body)
    control.fieldBinding = binding
    DslLayer.child(control) {}
  }

  def value(using cropper: ImageCropper): Media                   = cropper.valueProperty.get
  def value_=(media: Media)(using cropper: ImageCropper): Unit    = cropper.valueProperty.set(media)
  def valueProperty(using cropper: ImageCropper): Property[Media] = cropper.valueProperty
  def sourceProperty(using cropper: ImageCropper): Property[Media]      = cropper.sourceProperty
  def fileProperty(using cropper: ImageCropper): Property[File]         = cropper.fileProperty
  def messagesProperty(using cropper: ImageCropper): ReadOnlyProperty[Vector[String]] = cropper.messages

  def disabled(using cropper: ImageCropper): Boolean                = !cropper.editableProperty.get
  def disabled_=(value: Boolean)(using cropper: ImageCropper): Unit =
    cropper.editableProperty.set(!value)

  def aspectRatio(using cropper: ImageCropper): Option[Double]        = cropper.aspectRatioValue
  def aspectRatio_=(value: Double)(using cropper: ImageCropper): Unit =
    cropper.aspectRatioValue = Some(value)
  def aspectRatio_=(value: Option[Double])(using cropper: ImageCropper): Unit =
    cropper.aspectRatioValue = value

  def previewMaxWidth(using cropper: ImageCropper): Int = cropper.previewMaxWidthValue
  def previewMaxWidth_=(value: Int)(using cropper: ImageCropper): Unit =
    cropper.previewMaxWidthValue = value
  def previewMaxHeight(using cropper: ImageCropper): Int = cropper.previewMaxHeightValue
  def previewMaxHeight_=(value: Int)(using cropper: ImageCropper): Unit =
    cropper.previewMaxHeightValue = value

  def outputType(using cropper: ImageCropper): String                = cropper.outputTypeValue
  def outputType_=(value: String)(using cropper: ImageCropper): Unit =
    cropper.outputTypeValue = value
  def outputQuality(using cropper: ImageCropper): Double                = cropper.outputQualityValue
  def outputQuality_=(value: Double)(using cropper: ImageCropper): Unit =
    cropper.outputQualityValue = value

  def outputMaxWidth(using cropper: ImageCropper): Option[Int]        = cropper.outputMaxWidthValue
  def outputMaxWidth_=(value: Int)(using cropper: ImageCropper): Unit =
    cropper.outputMaxWidthValue = Some(value)
  def outputMaxWidth_=(value: Option[Int])(using cropper: ImageCropper): Unit =
    cropper.outputMaxWidthValue = value
  def outputMaxHeight(using cropper: ImageCropper): Option[Int] = cropper.outputMaxHeightValue
  def outputMaxHeight_=(value: Int)(using cropper: ImageCropper): Unit =
    cropper.outputMaxHeightValue = Some(value)
  def outputMaxHeight_=(value: Option[Int])(using cropper: ImageCropper): Unit =
    cropper.outputMaxHeightValue = value

  def thumbnailMaxWidth(using cropper: ImageCropper): Int = cropper.thumbnailMaxWidthValue
  def thumbnailMaxWidth_=(value: Int)(using cropper: ImageCropper): Unit =
    cropper.thumbnailMaxWidthValue = value
  def thumbnailMaxHeight(using cropper: ImageCropper): Int = cropper.thumbnailMaxHeightValue
  def thumbnailMaxHeight_=(value: Int)(using cropper: ImageCropper): Unit =
    cropper.thumbnailMaxHeightValue = value

  def windowTitle_=[T](value: T)(using
      cropper: ImageCropper,
      textValue: TextValue[T]
  ): Unit =
    cropper.bindWindowTitle(textValue.asReadOnlyProperty(value)(using cropper))

  def windowTitle(using cropper: ImageCropper): String =
    cropper.windowTitleProperty.get

  def addValidator(check: Check[Media])(using cropper: ImageCropper): Unit =
    cropper.checks.add(check)

  private[forms] def hasImageData(media: Media): Boolean =
    Option(media).exists(value => Option(value.data.get).exists(_.trim.nonEmpty))

  private[forms] def mimeTypeFromDataUrl(dataUrl: String): Option[String] = {
    val value = Option(dataUrl).getOrElse("")
    if (!value.startsWith("data:")) None
    else {
      val semi  = value.indexOf(';', 5)
      val comma = value.indexOf(',', 5)
      Seq(semi, comma).filter(_ > 5).sorted.headOption.map(value.substring(5, _))
    }
  }

  private[forms] def base64FromDataUrl(dataUrl: String): Option[String] = {
    val value = Option(dataUrl).getOrElse("")
    if (!value.startsWith("data:")) None
    else {
      val comma = value.indexOf(',', 5)
      Option.when(comma >= 0)(value.substring(comma + 1))
    }
  }

  private[forms] def toDataUrl(contentType: String, dataOrUrl: String): Option[String] = {
    val data = Option(dataOrUrl).map(_.trim).getOrElse("")
    if (data.isEmpty) None
    else if (
      data.startsWith("data:") || data.startsWith("http://") ||
      data.startsWith("https://") || data.startsWith("blob:")
    ) Some(data)
    else {
      val normalizedType = Option(contentType).map(_.trim).getOrElse("")
      Option.when(normalizedType.nonEmpty)(s"data:$normalizedType;base64,$data")
    }
  }

  private[forms] def scaledSize(
      width: Int,
      height: Int,
      maxWidth: Option[Int],
      maxHeight: Option[Int]
  ): (Int, Int) = {
    val sourceWidth  = max(1, width)
    val sourceHeight = max(1, height)
    val widthScale   = maxWidth.filter(_ > 0).map(_.toDouble / sourceWidth).getOrElse(1.0)
    val heightScale  = maxHeight.filter(_ > 0).map(_.toDouble / sourceHeight).getOrElse(1.0)
    val scale        = min(1.0, min(widthScale, heightScale))
    max(1, math.round(sourceWidth * scale).toInt) ->
      max(1, math.round(sourceHeight * scale).toInt)
  }

  private[forms] def context2d(canvas: HTMLCanvasElement): Option[CanvasRenderingContext2D] =
    Option(canvas)
      .flatMap(value => Option(value.getContext("2d")))
      .map(_.asInstanceOf[CanvasRenderingContext2D])

  private[forms] def themeColor(name: String, fallback: String): String =
    try {
      Option(dom.window.getComputedStyle(dom.document.documentElement).getPropertyValue(name))
        .map(_.trim)
        .filter(_.nonEmpty)
        .getOrElse(fallback)
    } catch {
      case NonFatal(_) => fallback
    }

  private def positive(value: Int, fallback: Int): Int =
    if (value > 0) value else fallback
}
