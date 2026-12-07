package com.anjunar.scalaee.ui.javafx.richtext

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.control.ControlComponent
import com.anjunar.scalaee.ui.javafx.fx.{FxBooleanSource, FxThreadGuard}
import javafx.beans.Observable
import javafx.beans.property.{ReadOnlyBooleanProperty, ReadOnlyBooleanWrapper, ReadOnlyIntegerProperty, ReadOnlyIntegerWrapper}
import javafx.scene.text.Font
import jfx.incubator.scene.control.richtext.{CodeArea, SyntaxDecorator, TextPos}
import jfx.incubator.scene.control.richtext.model.{CodeTextModel, ContentChange, RichParagraph, StyledTextModel}

import java.util.Locale
import scala.util.matching.Regex

/** Token classes of the regex highlighter; each maps to the CSS style class `code-<name>`. */
enum TokenKind(val styleClass: String):
  case Keyword    extends TokenKind("code-keyword")
  case Type       extends TokenKind("code-type")
  case Text       extends TokenKind("code-string")
  case Comment    extends TokenKind("code-comment")
  case Number     extends TokenKind("code-number")
  case Tag        extends TokenKind("code-tag")
  case Attribute  extends TokenKind("code-attribute")
  case Annotation extends TokenKind("code-annotation")
  case Heading    extends TokenKind("code-heading")

/** A line-based highlighting grammar: the first rule matching at a position wins. */
final case class Syntax(name: String, rules: Seq[(Regex, TokenKind)]):
  def tokens(line: String): Vector[(Int, Int, TokenKind)] =
    if rules.isEmpty || line.isEmpty then Vector.empty
    else
      val out = Vector.newBuilder[(Int, Int, TokenKind)]
      val matchers = rules.map((regex, kind) => (regex.pattern.matcher(line), kind))
      var pos = 0
      while pos < line.length do
        var best: Option[(Int, Int, TokenKind)] = None
        matchers.foreach { (matcher, kind) =>
          if matcher.find(pos) then
            val start = matcher.start()
            val end   = matcher.end()
            if end > start && best.forall(b => start < b._1) then best = Some((start, end, kind))
        }
        best match
          case Some(token @ (_, end, _)) =>
            out += token
            pos = end
          case None => pos = line.length
      out.result()

object Syntax:
  val Plain: Syntax = Syntax("text", Nil)

  private def words(list: String): Regex = ("\\b(?:" + list.trim.split("\\s+").mkString("|") + ")\\b").r
  private val doubleQuoted = "\"(?:[^\"\\\\]|\\\\.)*\"?".r
  private val singleQuoted = "'(?:[^'\\\\]|\\\\.)*'?".r
  private val number       = "\\b(?:0[xX][0-9a-fA-F_]+|\\d[\\d_]*(?:\\.\\d+)?(?:[eE][+-]?\\d+)?[lLfFdD]?)\\b".r
  private val typeName     = "\\b[A-Z][A-Za-z0-9_]*\\b".r
  private val slashComment = "//.*|/\\*.*?(?:\\*/|$)".r
  private val hashComment  = "#.*".r

  private def cLike(name: String, keywords: String, extra: (Regex, TokenKind)*): Syntax =
    Syntax(name, Seq(
      slashComment -> TokenKind.Comment,
      doubleQuoted -> TokenKind.Text,
      singleQuoted -> TokenKind.Text,
      "@[A-Za-z_][\\w.]*".r -> TokenKind.Annotation
    ) ++ extra ++ Seq(words(keywords) -> TokenKind.Keyword, number -> TokenKind.Number, typeName -> TokenKind.Type))

  private val scalaSyntax = cLike("scala",
    "abstract case catch class def do else enum export extends final finally for given if implicit import lazy match new object override package private protected return sealed super then this throw trait try type using val var while with yield true false null")
  private val javaSyntax = cLike("java",
    "abstract assert boolean break byte case catch char class const continue default do double else enum extends final finally float for goto if implements import instanceof int interface long native new package private protected public record return sealed short static super switch synchronized this throw throws transient try var void volatile while yield true false null")
  private val kotlinSyntax = cLike("kotlin",
    "as break class continue do else false for fun if in interface is null object package return super this throw true try typealias val var when while by catch constructor data enum finally get import init internal open override private protected public sealed set companion lateinit")
  private val jsSyntax = cLike("javascript",
    "async await break case catch class const continue debugger default delete do else export extends finally for function if import in instanceof let new of return static super switch this throw try typeof var void while with yield true false null undefined interface type enum implements")
  private val cSyntax = cLike("c",
    "auto break case char const continue default do double else enum extern float for goto if inline int long register return short signed sizeof static struct switch typedef union unsigned void volatile while class namespace template typename public private protected virtual override new delete this nullptr true false using operator constexpr noexcept",
    "^\\s*#\\s*\\w+".r -> TokenKind.Annotation)
  private val csSyntax = cLike("csharp",
    "abstract as base bool break byte case catch char class const continue decimal default delegate do double else enum event explicit extern false finally fixed float for foreach goto if implicit in int interface internal is lock long namespace new null object operator out override params private protected public readonly ref return sealed short static string struct switch this throw true try typeof uint ulong using var virtual void while async await")
  private val goSyntax = cLike("go",
    "break case chan const continue default defer else fallthrough for func go goto if import interface map package range return select struct switch type var true false nil")
  private val rustSyntax = cLike("rust",
    "as async await break const continue crate dyn else enum extern false fn for if impl in let loop match mod move mut pub ref return self Self static struct super trait true type unsafe use where while")
  private val pythonSyntax = Syntax("python", Seq(
    hashComment -> TokenKind.Comment,
    "\"\"\".*?(?:\"\"\"|$)|'''.*?(?:'''|$)".r -> TokenKind.Text,
    doubleQuoted -> TokenKind.Text, singleQuoted -> TokenKind.Text,
    "@[\\w.]+".r -> TokenKind.Annotation,
    words("and as assert async await break class continue def del elif else except False finally for from global if import in is lambda None nonlocal not or pass raise return True try while with yield") -> TokenKind.Keyword,
    number -> TokenKind.Number, typeName -> TokenKind.Type))
  private val shellSyntax = Syntax("shell", Seq(
    hashComment -> TokenKind.Comment, doubleQuoted -> TokenKind.Text, singleQuoted -> TokenKind.Text,
    "\\$\\{?[\\w@#?$!*-]+\\}?".r -> TokenKind.Attribute,
    words("if then else elif fi for while until do done case esac in function return local export source alias echo exit set unset") -> TokenKind.Keyword,
    number -> TokenKind.Number))
  private val powershellSyntax = Syntax("powershell", Seq(
    hashComment -> TokenKind.Comment, doubleQuoted -> TokenKind.Text, singleQuoted -> TokenKind.Text,
    "\\$[\\w:]+".r -> TokenKind.Attribute,
    "(?i)\\b(?:begin|break|catch|class|continue|data|do|dynamicparam|else|elseif|end|exit|filter|finally|for|foreach|from|function|if|in|param|process|return|switch|throw|trap|try|until|using|var|while)\\b".r -> TokenKind.Keyword,
    "\\b[A-Z][a-z]+-[A-Z]\\w+\\b".r -> TokenKind.Type, number -> TokenKind.Number))
  private val batchSyntax = Syntax("batch", Seq(
    "(?i)^\\s*(?:rem\\b.*|::.*)".r -> TokenKind.Comment, doubleQuoted -> TokenKind.Text,
    "%[\\w~:]+%?|!\\w+!".r -> TokenKind.Attribute,
    "(?i)\\b(?:if|else|for|in|do|goto|call|set|setlocal|endlocal|echo|exit|not|exist|defined|errorlevel)\\b".r -> TokenKind.Keyword))
  private val sqlSyntax = Syntax("sql", Seq(
    "--.*".r -> TokenKind.Comment, singleQuoted -> TokenKind.Text, doubleQuoted -> TokenKind.Text,
    "(?i)\\b(?:select|from|where|insert|into|values|update|set|delete|create|table|drop|alter|add|index|view|join|left|right|inner|outer|on|group|by|order|having|limit|offset|as|and|or|not|null|is|in|like|between|distinct|union|all|primary|key|foreign|references|default|constraint|case|when|then|else|end|exists|with)\\b".r -> TokenKind.Keyword,
    number -> TokenKind.Number))
  private val markupSyntax = Syntax("xml", Seq(
    "<!--.*?(?:-->|$)".r -> TokenKind.Comment,
    "</?[\\w:.-]+|/?>|<\\?[\\w:-]+|\\?>|<!\\w+".r -> TokenKind.Tag,
    "[\\w:.-]+(?==)".r -> TokenKind.Attribute,
    doubleQuoted -> TokenKind.Text, singleQuoted -> TokenKind.Text,
    "&[#\\w]+;".r -> TokenKind.Number))
  private val cssSyntax = Syntax("css", Seq(
    "/\\*.*?(?:\\*/|$)".r -> TokenKind.Comment, doubleQuoted -> TokenKind.Text, singleQuoted -> TokenKind.Text,
    "[-\\w]+(?=\\s*:)".r -> TokenKind.Attribute,
    "[.#][-\\w]+|@[-\\w]+".r -> TokenKind.Type,
    "#[0-9a-fA-F]{3,8}\\b|-?\\d+(?:\\.\\d+)?(?:px|em|rem|%|s|ms|pt)?".r -> TokenKind.Number))
  private val jsonSyntax = Syntax("json", Seq(
    "\"(?:[^\"\\\\]|\\\\.)*\"(?=\\s*:)".r -> TokenKind.Attribute,
    doubleQuoted -> TokenKind.Text,
    "\\b(?:true|false|null)\\b".r -> TokenKind.Keyword,
    "-?\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?".r -> TokenKind.Number))
  private val yamlSyntax = Syntax("yaml", Seq(
    hashComment -> TokenKind.Comment,
    "^\\s*-?\\s*[\\w.\"' -]+?(?=\\s*:(?:\\s|$))".r -> TokenKind.Attribute,
    doubleQuoted -> TokenKind.Text, singleQuoted -> TokenKind.Text,
    "\\b(?:true|false|null|yes|no|on|off)\\b".r -> TokenKind.Keyword,
    "^---$|^\\.\\.\\.$|[&*][\\w-]+|![\\w!-]+".r -> TokenKind.Annotation,
    "-?\\b\\d+(?:\\.\\d+)?\\b".r -> TokenKind.Number))
  private val iniSyntax = Syntax("ini", Seq(
    "^\\s*[#;].*".r -> TokenKind.Comment,
    "^\\s*\\[[^\\]]*\\]".r -> TokenKind.Type,
    "^\\s*[\\w.\"-]+(?=\\s*[=:])".r -> TokenKind.Attribute,
    doubleQuoted -> TokenKind.Text, singleQuoted -> TokenKind.Text,
    "\\b(?:true|false)\\b".r -> TokenKind.Keyword,
    "-?\\b\\d+(?:\\.\\d+)?\\b".r -> TokenKind.Number))
  private val markdownSyntax = Syntax("markdown", Seq(
    "^#{1,6}\\s.*".r -> TokenKind.Heading,
    "`[^`]*`?".r -> TokenKind.Text,
    "\\*\\*[^*]+\\*\\*|__[^_]+__".r -> TokenKind.Keyword,
    "\\[[^\\]]*\\]\\([^)]*\\)".r -> TokenKind.Attribute,
    "^\\s*(?:[-*+]|\\d+\\.)\\s".r -> TokenKind.Annotation,
    "^>.*".r -> TokenKind.Comment))

  private val byExtension: Map[String, Syntax] = Map(
    "scala" -> scalaSyntax, "sc" -> scalaSyntax, "sbt" -> scalaSyntax,
    "java" -> javaSyntax, "groovy" -> javaSyntax, "gradle" -> javaSyntax,
    "kt" -> kotlinSyntax, "kts" -> kotlinSyntax,
    "js" -> jsSyntax, "mjs" -> jsSyntax, "cjs" -> jsSyntax, "ts" -> jsSyntax, "tsx" -> jsSyntax, "jsx" -> jsSyntax,
    "c" -> cSyntax, "h" -> cSyntax, "cpp" -> cSyntax, "cc" -> cSyntax, "cxx" -> cSyntax, "hpp" -> cSyntax, "hxx" -> cSyntax,
    "cs" -> csSyntax, "go" -> goSyntax, "rs" -> rustSyntax, "py" -> pythonSyntax, "pyw" -> pythonSyntax,
    "sh" -> shellSyntax, "bash" -> shellSyntax, "zsh" -> shellSyntax,
    "ps1" -> powershellSyntax, "psm1" -> powershellSyntax, "bat" -> batchSyntax, "cmd" -> batchSyntax,
    "sql" -> sqlSyntax,
    "xml" -> markupSyntax, "html" -> markupSyntax, "htm" -> markupSyntax, "xhtml" -> markupSyntax, "svg" -> markupSyntax,
    "fxml" -> markupSyntax, "pom" -> markupSyntax, "xsd" -> markupSyntax, "xsl" -> markupSyntax, "csproj" -> markupSyntax,
    "css" -> cssSyntax, "scss" -> cssSyntax, "less" -> cssSyntax,
    "json" -> jsonSyntax, "jsonc" -> jsonSyntax,
    "yaml" -> yamlSyntax, "yml" -> yamlSyntax,
    "toml" -> iniSyntax, "ini" -> iniSyntax, "cfg" -> iniSyntax, "conf" -> iniSyntax, "properties" -> iniSyntax,
    "md" -> markdownSyntax, "markdown" -> markdownSyntax
  )

  private val byFileName: Map[String, Syntax] = Map(
    "makefile" -> shellSyntax, "dockerfile" -> shellSyntax, ".bashrc" -> shellSyntax, ".profile" -> shellSyntax,
    ".gitignore" -> iniSyntax, ".editorconfig" -> iniSyntax, "cmakelists.txt" -> shellSyntax
  )

  def forFileName(name: String): Option[Syntax] =
    val lower = name.toLowerCase(Locale.ROOT)
    byFileName.get(lower).orElse {
      val dot = lower.lastIndexOf('.')
      if dot >= 0 then byExtension.get(lower.substring(dot + 1)) else None
    }

  def names: Seq[String] = (byExtension.values ++ byFileName.values).map(_.name).toVector.distinct.sorted

  def byName(name: String): Option[Syntax] =
    (byExtension.values ++ byFileName.values).find(_.name == name).orElse(Option.when(name == Plain.name)(Plain))

/** `SyntaxDecorator` turning [[Syntax]] tokens into style-class segments (colours come from CSS).
  * Text outside a token carries [[RegexSyntaxDecorator.PlainClass]], so a theme can colour it too;
  * the incubator otherwise paints it black whatever the background.
  */
private final class RegexSyntaxDecorator(syntax: Syntax) extends SyntaxDecorator:
  override def createRichParagraph(model: CodeTextModel, index: Int): RichParagraph =
    val text    = model.getPlainText(index)
    val builder = RichParagraph.builder()
    var pos     = 0
    syntax.tokens(text).foreach { (start, end, kind) =>
      if start > pos then builder.addWithStyleNames(text.substring(pos, start), RegexSyntaxDecorator.PlainClass)
      builder.addWithStyleNames(text.substring(start, end), kind.styleClass)
      pos = end
    }
    if pos < text.length || text.isEmpty then builder.addWithStyleNames(text.substring(pos), RegexSyntaxDecorator.PlainClass)
    builder.build()

  override def handleChange(model: CodeTextModel, start: TextPos, end: TextPos, top: Int, added: Int, bottom: Int): Unit = ()

private object RegexSyntaxDecorator:
  /** Style class of text outside any token, plain text included. */
  val PlainClass = "code-text"

/** Code editor on the rich text incubator's `CodeArea` (§15.2 Nr. 11). All incubator types stay
  * inside this class, so a changed incubator API is absorbed here.
  */
class CodeEditor extends ControlComponent[CodeArea]:
  private val modifiedWrapper = new ReadOnlyBooleanWrapper(false)
  private val lineWrapper     = new ReadOnlyIntegerWrapper(1)
  private val columnWrapper   = new ReadOnlyIntegerWrapper(1)
  private var loading         = false

  override protected def createNode(): CodeArea =
    val area = new CodeArea()
    area.getStyleClass.add("code-editor")
    area.setLineNumbersEnabled(true)
    area.setHighlightCurrentParagraph(true)
    area.setSyntaxDecorator(new RegexSyntaxDecorator(Syntax.Plain))
    area.getModel.addListener((change: ContentChange) => if change.isEdit && !loading then modifiedWrapper.set(true))
    area.caretPositionProperty().subscribe { (pos: TextPos) =>
      if pos != null then
        lineWrapper.set(pos.index() + 1)
        columnWrapper.set(pos.offset() + 1)
    }
    area

  private def area: CodeArea = node

  /** Whether the text changed since [[load]] or [[markSaved]]. */
  def modified: ReadOnlyBooleanProperty = modifiedWrapper.getReadOnlyProperty
  def caretLine: ReadOnlyIntegerProperty = lineWrapper.getReadOnlyProperty
  def caretColumn: ReadOnlyIntegerProperty = columnWrapper.getReadOnlyProperty

  def text: String = area.getText

  def lineCount: Int = area.getParagraphCount

  /** Replaces the whole text without an undo step and clears the modified flag. */
  def load(value: String): Unit =
    FxThreadGuard.checkNodeMutation(area, "CodeEditor.text")
    loading = true
    try
      area.setText(value)
      area.clearUndoRedo()
      area.select(TextPos.ZERO)
    finally loading = false
    modifiedWrapper.set(false)

  def markSaved(): Unit = modifiedWrapper.set(false)

  def undo(): Unit = area.undo()
  def redo(): Unit = area.redo()

  def goToLine(line: Int): Unit =
    val target = math.max(0, math.min(line - 1, area.getParagraphCount - 1))
    area.select(TextPos.ofLeading(target, 0))
    area.requestFocus()

  /** Copies the caret's line below itself (§2.1 Editor). */
  def duplicateLine(): Unit =
    val caret = area.getCaretPosition
    if caret != null then
      val index = caret.index()
      val line  = area.getPlainText(index)
      area.insertText(area.getParagraphEnd(index), "\n" + line, null)
      area.select(TextPos.ofLeading(index + 1, caret.offset()))

  /** Selects the next match after the selection (or before it, backwards); wraps around. */
  def find(query: String, matchCase: Boolean, backwards: Boolean = false): Boolean =
    if query.isEmpty then false
    else
      val count = area.getParagraphCount
      val sel   = area.getSelection
      val from  = if sel == null then TextPos.ZERO else if backwards then sel.getMin else sel.getMax
      def norm(s: String) = if matchCase then s else s.toLowerCase(Locale.ROOT)
      val needle = norm(query)
      var found: Option[(Int, Int)] = None
      var step = 0
      while found.isEmpty && step <= count do
        val index =
          if backwards then Math.floorMod(from.index() - step, count)
          else (from.index() + step) % count
        val line = norm(area.getPlainText(index))
        val hit =
          if backwards then
            // A match must end at or before the selection start on the first line.
            val end = if step == 0 then from.offset() else line.length
            if end < needle.length then -1 else line.lastIndexOf(needle, end - needle.length)
          else line.indexOf(needle, if step == 0 then from.offset() else 0)
        if hit >= 0 then found = Some(index -> hit)
        step += 1
      found.foreach { (index, offset) =>
        area.select(TextPos.ofLeading(index, offset), TextPos.ofLeading(index, offset + query.length))
      }
      found.isDefined

  /** Replaces the selection when it matches `query`, then finds the next match. */
  def replace(query: String, replacement: String, matchCase: Boolean): Boolean =
    val sel = area.getSelection
    if sel != null && !sel.isCollapsed && sel.getMin.index() == sel.getMax.index() then
      val selected = area.getPlainText(sel.getMin.index()).substring(sel.getMin.offset(), sel.getMax.offset())
      if (if matchCase then selected == query else selected.equalsIgnoreCase(query)) then
        area.replaceText(sel.getMin, sel.getMax, replacement, true)
    find(query, matchCase)

  /** Replaces every match; returns how many were replaced. */
  def replaceAll(query: String, replacement: String, matchCase: Boolean): Int =
    if query.isEmpty then 0
    else
      var replaced = 0
      (0 until area.getParagraphCount).foreach { index =>
        val line    = area.getPlainText(index)
        val pattern = java.util.regex.Pattern.compile(java.util.regex.Pattern.quote(query), if matchCase then 0 else java.util.regex.Pattern.CASE_INSENSITIVE | java.util.regex.Pattern.UNICODE_CASE)
        val matcher = pattern.matcher(line)
        var hits = 0
        while matcher.find() do hits += 1
        if hits > 0 then
          val updated = matcher.replaceAll(java.util.regex.Matcher.quoteReplacement(replacement))
          area.replaceText(TextPos.ofLeading(index, 0), area.getParagraphEnd(index), updated, true)
          replaced += hits
      }
      replaced

  private[richtext] def applySyntax(syntax: Syntax): Unit =
    currentSyntax = syntax
    // Plain text gets a decorator too, so its segments carry the themable `code-text` class.
    area.setSyntaxDecorator(new RegexSyntaxDecorator(syntax))

  private var currentSyntax: Syntax = Syntax.Plain
  private[richtext] def syntaxValue: Syntax = currentSyntax
  private[richtext] def editableValue: Boolean = area.isEditable
  private[richtext] def wrapValue: Boolean = area.isWrapText
  private[richtext] def lineNumbersValue: Boolean = area.isLineNumbersEnabled
  private[richtext] def fontValue: Font = area.getFont
  private[richtext] def setEditableValue(value: Boolean): Unit = area.setEditable(value)
  private[richtext] def setWrapValue(value: Boolean): Unit = area.setWrapText(value)
  private[richtext] def setLineNumbersValue(value: Boolean): Unit = area.setLineNumbersEnabled(value)
  private[richtext] def setFontValue(value: Font): Unit = area.setFont(value)

object CodeEditor:
  def codeEditor(body: CodeEditor ?=> Unit = (_: CodeEditor) ?=> ())(using AbstractComponent): CodeEditor =
    DslLayer.child(new CodeEditor)(body)

  def syntax_=[C <: AbstractComponent](value: Syntax)(using scope: C)(using ev: C <:< CodeEditor): Unit =
    ev(scope).applySyntax(value)

  def syntax[C <: AbstractComponent](using scope: C)(using ev: C <:< CodeEditor): Syntax = ev(scope).syntaxValue

  def codeEditable_=[C <: AbstractComponent](value: Boolean)(using scope: C)(using ev: C <:< CodeEditor): Unit =
    ev(scope).setEditableValue(value)

  def codeEditable[C <: AbstractComponent](using scope: C)(using ev: C <:< CodeEditor): Boolean = ev(scope).editableValue

  def wrapLines_=[C <: AbstractComponent](value: Boolean)(using scope: C)(using ev: C <:< CodeEditor): Unit =
    ev(scope).setWrapValue(value)

  def wrapLines_=[C <: AbstractComponent, S <: Observable](value: S)(using scope: C)(using ev: C <:< CodeEditor, src: FxBooleanSource[S]): Unit =
    val editor = ev(scope)
    editor.ownFx(src.observe(value)(v => if !editor.isDisposed then editor.setWrapValue(v)))

  def wrapLines[C <: AbstractComponent](using scope: C)(using ev: C <:< CodeEditor): Boolean = ev(scope).wrapValue

  def lineNumbers_=[C <: AbstractComponent](value: Boolean)(using scope: C)(using ev: C <:< CodeEditor): Unit =
    ev(scope).setLineNumbersValue(value)

  def lineNumbers[C <: AbstractComponent](using scope: C)(using ev: C <:< CodeEditor): Boolean = ev(scope).lineNumbersValue

  def codeFont_=[C <: AbstractComponent](value: Font)(using scope: C)(using ev: C <:< CodeEditor): Unit =
    ev(scope).setFontValue(value)

  def codeFont[C <: AbstractComponent](using scope: C)(using ev: C <:< CodeEditor): Font = ev(scope).fontValue
