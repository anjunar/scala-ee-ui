package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.property.{Property, Subscription}
import com.anjunar.scalaee.ui.browser.{EventRule, HtmlText, Keys}
import com.anjunar.scalaee.ui.ssr.SsrHostElement
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.collection.mutable
import scala.util.Random

/** The mirror, the batches and the player against each other (ARCHITECTURE 16.2). */
class MirrorSpec extends AnyFlatSpec with Matchers {

  private final class Pair(anchors: Boolean = false) {
    val recorder = new Recorder(anchors)
    val root     = recorder.container
    val screen   = new SsrHostElement("div")
    val player   = new Player(screen, (_, _, _, _) => ())

    def batch(): String | Null = recorder.batch(0)
    def play(): String = {
      val text = batch()
      if (text != null) { val _ = player.play(text.nn) }
      if (text == null) "" else text.nn
    }
    def element(tag: String): RemoteElement = root.newElement(tag).asInstanceOf[RemoteElement]
    def text(value: String): RemoteText     = root.newText(value).asInstanceOf[RemoteText]
    def html: String                        = screen.renderChildrenHtml().replace(HtmlText.Boundary, "")
  }

  "A new node" should "go out once and whole, as it is at the end of the turn" in {
    val pair = new Pair
    val row  = pair.element("li")
    pair.root.insertBefore(row, None)
    row.setAttribute("class", "a")
    row.setAttribute("class", "b")
    row.setStyle("color", "red")
    row.setProperty("hidden", true)
    row.insertBefore(pair.text("one \"1\"\n"), None)
    row.on("click")(_ => ())
    pair.play() shouldBe """[1,0,[0,1,0,[3,"li",["class","b"],["hidden",true],["color","red"],["click"],[4,0,"one \"1\"\n"]]]]"""
    pair.play() shouldBe ""
  }

  "A value" should "go out once per turn, and nothing for what came and went in it" in {
    val pair = new Pair
    val text = pair.text("a")
    val box  = pair.element("p")
    pair.root.insertBefore(box, None)
    box.insertBefore(text, None)
    pair.play()

    text.setText("b")
    text.setText("c")
    box.setAttribute("title", "x")
    box.removeAttribute("title")
    val passing = pair.element("b")
    pair.root.insertBefore(passing, None)
    pair.root.removeChild(passing)
    pair.play() shouldBe """[2,0,[3,4,"c"],[4,3,"title",null]]"""

    pair.root.insertBefore(passing, Some(box))
    pair.root.removeChild(passing)
    pair.play() shouldBe ""
  }

  "A list" should "move as few nodes as its new order needs" in {
    val pair = new Pair
    val rows = (0 until 6).map { index =>
      val row = pair.element("i")
      row.setAttribute("id", index.toString)
      pair.root.insertBefore(row, None)
      row
    }
    pair.play()
    // The first goes to the end: one move, whatever the length of the list.
    pair.root.insertBefore(rows(0), None)
    pair.play() shouldBe "[2,0,[1,1,0,3]]"
    // Two change places.
    pair.root.insertBefore(rows(4), Some(rows(1)))
    pair.play() shouldBe "[3,0,[1,1,4,7]]"
    pair.root.removeChild(rows(2))
    pair.root.removeChild(rows(3))
    pair.play() shouldBe "[4,0,[2,1,5,6],[9,5,6]]"
    pair.html shouldBe """<i id="4"></i><i id="1"></i><i id="5"></i><i id="0"></i>"""
  }

  "An element that comes back after its batch" should "go out as a new one, with the user's edits forgotten" in {
    val pair  = new Pair
    val field = pair.element("input")
    pair.root.insertBefore(field, None)
    pair.play()
    field.id shouldBe 3
    pair.player.edit(3)
    field.edits = 1
    field.report("typed") shouldBe true
    pair.root.removeChild(field)
    pair.play()
    pair.player.size shouldBe 1
    pair.recorder.element(3) shouldBe null
    pair.root.insertBefore(field, None)
    pair.play() shouldBe """[3,0,[0,1,0,[4,"input",0,["value","typed"]]]]"""
    field.edits shouldBe 0
    pair.recorder.element(4) shouldBe field
  }

  "What the DOM refuses" should "be refused in the page, and not in the browser" in {
    val pair = new Pair
    val box  = pair.element("p")
    pair.root.insertBefore(box, None)
    an[IllegalArgumentException] should be thrownBy pair.element("p onclick=x")
    an[IllegalArgumentException] should be thrownBy box.setAttribute("a b", "c")
    an[IllegalArgumentException] should be thrownBy box.setProperty("onclick", new Object)
    box.setStyle("color", "red;background:url(x)")
    an[IllegalArgumentException] should be thrownBy box.insertBefore(box, None)
    an[IllegalArgumentException] should be thrownBy box.insertBefore(pair.text("x"), Some(pair.text("y")))
    pair.play() shouldBe """[1,0,[0,1,0,[3,"p"]]]"""
  }

  "The comments of virtual components" should "stay in the page unless they are asked for" in {
    val without = new Pair
    val withAll = new Pair(anchors = true)
    Seq(without, withAll).foreach { pair =>
      val start = pair.root.newComment("ui:x:start")
      pair.root.insertBefore(start, None)
      pair.root.insertBefore(pair.text("a"), None)
      pair.root.insertBefore(pair.root.newComment("ui:x:end"), None)
    }
    without.play() shouldBe """[1,0,[0,1,0,[3,0,"a"]]]"""
    withAll.play() shouldBe """[1,0,[0,1,0,[3,1,"ui:x:start"],[4,0,"a"],[5,1,"ui:x:end"]]]"""
  }

  "The parts of a tree" should "change places, the outer one into the inner" in {
    val pair                  = new Pair
    val Seq(outer, mid, deep) = Seq("article", "section", "p").map(pair.element)
    val other                 = pair.element("nav")
    pair.root.insertBefore(other, None)
    pair.root.insertBefore(outer, None)
    outer.insertBefore(mid, None)
    mid.insertBefore(deep, None)
    pair.play()
    // `outer` goes into `deep`, which hangs in the air until `mid` finds its place at the end.
    outer.removeChild(mid)
    deep.insertBefore(outer, None)
    other.insertBefore(mid, None)
    pair.play()
    pair.html shouldBe "<nav><section><p><article></article></p></section></nav>"
  }

  "A node that leaves its place for one that goes" should "go too" in {
    val pair = new Pair
    val box  = pair.element("p")
    val item = pair.element("b")
    pair.root.insertBefore(box, None)
    pair.root.insertBefore(item, None)
    pair.play()
    box.insertBefore(item, None)
    pair.root.removeChild(box)
    pair.play()
    pair.html shouldBe ""
    pair.player.size shouldBe 1
  }

  "Any changes of any tree" should "leave the browser with what the mirror has" in {
    val seeds = 1 to 60
    seeds.foreach { seed =>
      val random = new Random(seed)
      val pair   = new Pair(anchors = seed % 2 == 0)
      val pool   = mutable.ArrayBuffer[RemoteNode](pair.root)
      val ears   = mutable.ArrayBuffer.empty[Subscription]
      val rules  = Vector(EventRule.any, EventRule.never, EventRule.stop, Keys("a").plain, Keys("a", "b").prevent)
      val rule   = Property(rules(0)) // that of some of the listeners
      def aRule(): EventRule = rules(random.nextInt(rules.length))
      var names  = 0

      def anElement(): RemoteElement = {
        val elements = pool.collect { case element: RemoteElement => element }
        elements(random.nextInt(elements.length))
      }
      def aNode(): RemoteNode = pool(random.nextInt(pool.length))
      def insert(node: RemoteNode): Unit = {
        val parent = anElement()
        if (!node.containsNode(parent)) {
          val at = random.nextInt(parent.count + 1)
          parent.insertBefore(node, if (at == parent.count) None else Some(parent.children(at)))
        }
      }
      def step(): Unit = {
        names += 1
        random.nextInt(14) match {
          case 0 | 1 =>
            val node = random.nextInt(5) match {
              case 0 => pair.root.newComment(s"c$names").asInstanceOf[RemoteNode]
              case 1 => pair.text(s"t$names")
              case _ => pair.element(Seq("b", "i", "u")(random.nextInt(3)))
            }
            pool += node
            insert(node)
          case 2 | 3 | 4 => // a move, from wherever it is
            val node = aNode()
            if (!(node eq pair.root)) insert(node)
          case 5 | 6 =>
            val node = aNode()
            if (node.parentElement != null) node.parentElement.nn.removeChild(node)
          case 7 => if (random.nextInt(6) == 0) anElement().clearChildren()
          case 8 =>
            aNode() match {
              case text: RemoteText => text.setText(s"t$names")
              case _                => ()
            }
          case 9 =>
            val element = anElement()
            if (!(element eq pair.root))
              if (random.nextBoolean()) element.setAttribute("a", names.toString) else element.removeAttribute("a")
          case 10 => ears += anElement().on(Seq("x", "y")(random.nextInt(2)), aRule())(_ => ())
          case 11 =>
            val name = Seq("x", "y")(random.nextInt(2))
            ears += (if (random.nextInt(3) == 0) anElement().onWindow(name, rule)(_ => ()) else anElement().on(name, rule)(_ => ()))
          case 12 => rule.set(aRule())
          case _  => if (ears.nonEmpty) ears.remove(random.nextInt(ears.length)).close()
        }
      }

      def show(node: RemoteNode, anchors: Boolean): String = node match {
        case text: RemoteText       => text.getText
        case comment: RemoteComment => if (anchors) s"<!--${comment.text}-->" else ""
        case element: RemoteElement =>
          val inner = (0 until element.count).map(index => show(element.children(index), anchors)).mkString
          if (element eq pair.root) inner
          else s"<${element.tagName}${element.attribute("a").fold("")(a => s""" a="$a"""")}>$inner</${element.tagName}>"
      }
      def listening(element: RemoteElement): Set[(String, EventRule)] = {
        val found   = Set.newBuilder[(String, EventRule)]
        var current = element.listeners
        while (current != null) {
          if (!current.nn.rule.isNever) found += current.nn.event -> current.nn.rule
          current = current.nn.next
        }
        found.result()
      }
      def compareListeners(element: RemoteElement): Unit = {
        val shown = Seq("x", "y").flatMap(name => pair.player.rulesAt(element.id, name).map(name -> _._2))
        shown.toSet shouldBe listening(element)
        shown should have size listening(element).size
        (0 until element.count).foreach(index => element.children(index) match {
          case child: RemoteElement => compareListeners(child)
          case _                    => ()
        })
      }
      def countIn(node: RemoteNode): Int = node match {
        case element: RemoteElement => 1 + (0 until element.count).map(index => countIn(element.children(index))).sum
        case _: RemoteComment       => if (seed % 2 == 0) 1 else 0
        case _                      => 1
      }

      (1 to 120).foreach { round =>
        (1 to 1 + random.nextInt(12)).foreach(_ => step())
        val batch = pair.play()
        withClue(s"seed $seed, round $round, batch $batch: ") {
          pair.html shouldBe show(pair.root, seed % 2 == 0)
          pair.player.size shouldBe countIn(pair.root)
          compareListeners(pair.root)
          compareListeners(pair.recorder.window)
        }
      }
    }
  }
}
