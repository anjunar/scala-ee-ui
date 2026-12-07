package com.anjunar.scalaee.ui.conformance

import com.anjunar.scalaee.property.{computed, ListProperty, ListStep, Property, Subscription}
import com.anjunar.scalaee.ui.component.*
import com.anjunar.scalaee.ui.context.Context
import com.anjunar.scalaee.ui.dsl.{DslLayer, DslScopeException}
import com.anjunar.scalaee.ui.statement.*
import com.anjunar.scalaee.ui.text.TextValue

import scala.collection.mutable
import scala.compiletime.testing.typeCheckErrors

final class FailingDispose extends Plain:
  override protected def onDispose(): Unit = throw new IllegalStateException("cleanup")

final class FailingCompose extends Box:
  override def compose(): Unit =
    leaf("inner")(using TextValue.string, this)
    throw new IllegalStateException("compose")

/** Tier 0 of the conformance suite (18.1, 18.2) as far as the kernel goes: every scenario logs the native operations of
  * the headless backend and checks its result. The log is compared across platforms.
  */
object Scenarios:
  import Headless.{count, line, mark, since}

  var failures = 0
  var checks   = 0

  def check(cond: Boolean, what: String): Unit =
    checks += 1
    if cond then line(s"  ok   $what")
    else
      failures += 1
      line(s"  FAIL $what")

  def attempt(body: => Any): Throwable | Null =
    try
      body
      null
    catch case e: Throwable => e

  def describe(e: Throwable | Null): String =
    if e == null then "nothing" else s"${e.getClass.getName}: ${e.getMessage}"

  def scenario(name: String)(body: => Unit): Unit =
    Headless.reset()
    line(s"== $name")
    try body
    catch
      case e: Throwable =>
        failures += 1
        line(s"  FAIL unexpected ${describe(e)}")

  final case class Root(screen: Screen, box: Box, env: UiEnvironment, dispatcher: HeadlessDispatcher)

  def root(checkThreads: Boolean = true)(body: Box ?=> Unit): Root =
    val dispatcher = new HeadlessDispatcher
    val env        = new UiEnvironment(dispatcher, LoggingErrors, checkThreads)
    val screen     = new Screen
    val b          = DslLayer.root(new Box, screen, env)(body)
    Root(screen, b, env, dispatcher)

  def texts(b: Box): Seq[String] = b.node.kids.map(_.text).toSeq
  def tree(r: Root): String      = r.screen.containerNode.render

  def stepName(step: ListStep[?]): String = step match
    case ListStep.Inserted(i, es)    => s"Inserted($i,${es.mkString("[", ",", "]")})"
    case ListStep.Removed(i, es)     => s"Removed($i,${es.mkString("[", ",", "]")})"
    case ListStep.Replaced(i, os, ns) => s"Replaced($i,${os.mkString("[", ",", "]")},${ns.mkString("[", ",", "]")})"
    case ListStep.Moved(f, t)        => s"Moved($f,$t)"
    case ListStep.Permuted(f, p)     => s"Permuted($f,${p.mkString("[", ",", "]")})"

  def all(): Unit =
    scenario("mount: the logical order becomes the physical order through virtual components (6.3)") {
      val flag  = Property(true)
      val items = ListProperty("C1", "C2")
      val r = root() {
        leaf("A")
        when(flag) { leaf("B") }
        foreach(items)(v => leaf(v))
        leaf("D")
      }
      line(s"  tree ${tree(r)}")
      check(texts(r.box) == Seq("A", "B", "C1", "C2", "D"), "physical order A B C1 C2 D")
      check(r.box.children.length == 4, "four logical children")
      flag.set(false)
      check(texts(r.box) == Seq("A", "C1", "C2", "D"), "when false removes B only")
      flag.set(true)
      check(texts(r.box) == Seq("A", "B", "C1", "C2", "D"), "when true puts B back between A and C1")
      items.clear()
      flag.set(false)
      items.add("C3")
      check(texts(r.box) == Seq("A", "C3", "D"), "an empty foreach after an empty when inserts before D")
    }

    scenario("nested virtual components: a when inside a foreach inside a when (6.3)") {
      val outer = Property(true)
      val rows  = ListProperty("r1", "r2")
      val inner = Property(false)
      val r = root() {
        leaf("start")
        when(outer) {
          foreach(rows) { v =>
            leaf(v)
            when(inner) { leaf(v + "+") }
          }
        }
        leaf("end")
      }
      check(texts(r.box) == Seq("start", "r1", "r2", "end"), "start r1 r2 end")
      inner.set(true)
      check(texts(r.box) == Seq("start", "r1", "r1+", "r2", "r2+", "end"), "each inner when inserts after its row")
      rows.insert(1, "rX")
      check(texts(r.box) == Seq("start", "r1", "r1+", "rX", "rX+", "r2", "r2+", "end"), "an inserted row lands between")
      outer.set(false)
      check(texts(r.box) == Seq("start", "end"), "the outer when removes everything inside")
      outer.set(true)
      check(texts(r.box) == Seq("start", "r1", "r1+", "rX", "rX+", "r2", "r2+", "end"), "and builds it again")
    }

    scenario("whenElse: the old branch is torn down before the new one is built (6.7)") {
      val flag = Property(true)
      val r    = root() { whenElse(flag) { leaf("yes") } { leaf("no") } }
      val m    = mark()
      flag.set(false)
      val ops    = since(m)
      val detach = ops.indexWhere(_.startsWith("detach"))
      val create = ops.indexWhere(_.startsWith("create"))
      check(detach >= 0 && create > detach, "the detach of 'yes' comes before the create of 'no'")
      check(texts(r.box) == Seq("no"), "shows 'no'")
    }

    scenario("foreach applies the five steps of Property (6.7)") {
      val list = ListProperty("a", "b", "c", "d", "e")
      list.onChange(c => line(s"  change ${c.steps.map(stepName).mkString(" ")}"))
      val r                     = root() { leaf("<"); foreach(list)(v => leaf(v)); leaf(">") }
      def shown                 = texts(r.box)
      def expected: Seq[String] = "<" +: list.snapshot :+ ">"
      var m                     = mark()
      list.add("f")
      check(shown == expected && count(m, "create") == 1, "Inserted: one row mounted, before '>'")
      m = mark()
      list.removeAt(1)
      check(shown == expected && count(m, "create") == 0 && count(m, "detach") == 1, "Removed: one row unmounted")
      m = mark()
      list.update(0, "x")
      check(shown == expected && count(m, "create") == 1 && count(m, "detach") == 1, "Replaced: unmounted and mounted in place")
      m = mark()
      list.move(0, 3)
      check(shown == expected && count(m, "create") == 0 && count(m, "move") == 1, "Moved: one native move, nothing rebuilt")
      m = mark()
      list.sortInPlace()
      check(shown == expected && count(m, "create") == 0, s"Permuted: sorted with ${count(m, "move")} moves, nothing rebuilt")
      m = mark()
      Property.batch {
        list.add("z")
        list.removeAt(0)
        list.move(0, 2)
      }
      check(shown == expected, "three steps in one delivery")
      list.setAll(Seq("q", "r"))
      check(shown == expected, "setAll")
      list.clear()
      check(shown == Seq("<", ">"), "clear")
    }

    scenario("foreachIndexed: the index holders follow the list, rows stay (6.7)") {
      val list = ListProperty("a", "b", "c")
      val r    = root() { foreachIndexed(list)((v, i) => leaf(i.map(n => s"$n:$v"))) }
      check(texts(r.box) == Seq("0:a", "1:b", "2:c"), "0:a 1:b 2:c")
      var m = mark()
      list.removeAt(0)
      check(texts(r.box) == Seq("0:b", "1:c") && count(m, "create") == 0, "a removal renumbers without rebuilding")
      m = mark()
      list.insert(0, "z")
      check(texts(r.box) == Seq("0:z", "1:b", "2:c") && count(m, "create") == 1, "an insertion renumbers, one row created")
      m = mark()
      list.move(2, 0)
      check(texts(r.box) == Seq("0:c", "1:z", "2:b") && count(m, "create") == 0, "a move renumbers, nothing rebuilt")
    }

    scenario("keyed foreach: a key that remains keeps its component (6.7)") {
      val data           = Property[Seq[(Int, String)]](Seq(1 -> "a", 2 -> "b", 3 -> "c"))
      val r              = root() { foreach(data, (e: (Int, String)) => e._1)(item => leaf(item.map(_._2))) }
      def ids            = r.box.node.kids.map(_.toString).toSeq
      val before         = ids
      check(texts(r.box) == Seq("a", "b", "c"), "a b c")
      val m = mark()
      data.set(Seq(3 -> "C", 1 -> "a", 4 -> "d"))
      check(texts(r.box) == Seq("C", "a", "d"), "order and values follow the source")
      check(ids(0) == before(2) && ids(1) == before(0), "keys 3 and 1 keep their nodes")
      check(count(m, "create") == 1 && count(m, "detach") == 1, "one row created, one removed")
      val e = attempt(data.set(Seq(1 -> "x", 1 -> "y")))
      line(s"  duplicate keys: ${describe(e)}")
      check(e != null, "duplicate keys are refused")
    }

    scenario("dynamic: a new value tears the old content down first (6.7)") {
      val mode = Property(1)
      val comp = Property[AbstractComponent](new Leaf("first"))
      val r = root() {
        dynamic(mode)(m => leaf(s"mode $m"))
        dynamic(comp)
      }
      check(texts(r.box) == Seq("mode 1", "first"), "mode 1, first")
      var m = mark()
      mode.set(2)
      val ops = since(m)
      check(
        ops.indexWhere(_.startsWith("detach")) < ops.indexWhere(_.startsWith("create")),
        "the old content is detached before the new is created"
      )
      check(texts(r.box) == Seq("mode 2", "first"), "mode 2 in the same place")
      m = mark()
      comp.set(new Leaf("second"))
      check(texts(r.box) == Seq("mode 2", "second"), "a component holder swaps the component")
    }

    scenario("move: native nodes move, components stay; context values are checked (6.5)") {
      var a: Leaf         = null
      var b1: Box         = null
      var b2: Box         = null
      var pair: Condition = null
      val r = root() {
        b1 = box {
          a = leaf("a")
          leaf("b")
          pair = when(Property(true)) { leaf("p"); leaf("q") }
        }
        b2 = box { leaf("c") }
      }
      var m = mark()
      Runtime.move(a, b2, 1)
      check(texts(b1) == Seq("b", "p", "q") && texts(b2) == Seq("c", "a"), "to another host")
      check(count(m, "create") == 0 && count(m, "detach") == 1 && count(m, "attach") == 1, "one detach, one attach")
      m = mark()
      Runtime.move(a, b2, 0)
      check(texts(b2) == Seq("a", "c") && count(m, "move") == 1, "within one host: one native move")
      Runtime.move(pair, b2, 1)
      check(texts(b1) == Seq("b") && texts(b2) == Seq("a", "p", "q", "c"), "a virtual component moves its nodes in order")
      val theme       = Context.create[String]("theme")
      var x: Leaf     = null
      var light: Box  = null
      DslLayer.renderInto(r.box) {
        box { theme.provide("dark"); x = leaf("x") }
        light = box { theme.provide("light") }
      }
      val before = tree(r)
      val e      = attempt(Runtime.move(x, light, 0))
      check(e.isInstanceOf[IllegalArgumentException] && tree(r) == before, "a move across context values is refused")
    }

    scenario("reorderChildren: the fewest native moves, around a pinned child (6.5)") {
      var p: PinBox = null
      root() { p = pinBox { (0 until 6).foreach(i => leaf(i.toString)) } }
      val kids = p.children
      var m    = mark()
      Runtime.reorderChildren(p, kids(5) +: kids.take(5))
      check(texts(p) == Seq("5", "0", "1", "2", "3", "4") && count(m, "move") == 1, "a rotation is one move")
      m = mark()
      Runtime.reorderChildren(p, p.children.reverse)
      check(texts(p) == Seq("4", "3", "2", "1", "0", "5") && count(m, "move") == 5, "a reversal of six is five moves")
      val pinned     = p.children(2)
      p.pinned = pinned
      val pinnedNode = pinned.hostNodeOption.get.toString
      m = mark()
      Runtime.reorderChildren(p, p.children.reverse)
      check(texts(p) == Seq("5", "0", "1", "2", "3", "4"), "reversed again")
      check(!since(m).exists(_.startsWith(s"move $pinnedNode ")), "the pinned child does not move")
    }

    scenario("slots: a named place is emptied before it is filled (6.2)") {
      val on       = Property(true)
      var f: Frame = null
      val r = root() {
        f = frame {
          top { leaf("title") }
          center { whenElse(on) { leaf("on") } { leaf("off") } }
        }
      }
      line(s"  tree ${tree(r)}")
      val m = mark()
      on.set(false)
      val ops = since(m)
      check(
        ops.indexOf(s"slot ${f.node}.center = -") >= 0 &&
          ops.indexOf(s"slot ${f.node}.center = -") < ops.indexWhere(_.startsWith("create")),
        "the center is emptied before its new content is created"
      )
      check(f.node.slot("center").text == "off", "the center shows 'off'")
      val e = attempt(DslLayer.renderInto(f) { top { leaf("second") } })
      check(e.isInstanceOf[IllegalStateException] && f.node.slot("top").text == "title", "a filled slot refuses a second child")
      val e2 = attempt(DslLayer.renderInto(r.box) { frame { center { box { top { leaf("x") } } } } })
      check(e2.isInstanceOf[DslScopeException], "top inside a box inside a frame is refused (D2)")
      check(r.box.node.kids.length == 1 && r.box.children.length == 1, "and rolled back: only the first frame remains")
    }

    scenario("detached children and a bound cell (6.2, 6.8)") {
      var owner: Box = null
      root() { owner = box { leaf("x") } }
      val cellNode = new HNode("cell", 99)
      cellNode.slotNames = Vector("graphic")
      cellNode.slotValues = Array(null)
      val item = Property("row 1")
      val cell = DslLayer.detached(
        new SlotComponent("graphic", () => cellNode.slot("graphic"), v => cellNode.setSlot("graphic", v)),
        owner
      ) { leaf(item) }
      check(texts(owner) == Seq("x"), "the owner's physical children are unchanged")
      check(cellNode.slot("graphic").text == "row 1", "the cell shows row 1")
      var m = mark()
      item.set("row 2")
      check(count(m, "create") == 0 && count(m, "text") == 1, "another item in a bound cell is one write")
      check(owner.detachedChildren.length == 1, "the owner holds one detached child")
      val e = attempt(DslLayer.detached(new Plain, owner) { leaf("lost") })
      check(e.isInstanceOf[IllegalStateException] && texts(owner) == Seq("x"), "a virtual detached root that is no slot is refused")
      Runtime.unmount(owner)
      check(cell.isDisposed, "releasing the owner releases the detached subtree")
      m = mark()
      item.set("row 3")
      check(since(m).isEmpty, "nothing listens after the release")
    }

    scenario("rollback: a failing block leaves nothing behind (6.5)") {
      val r          = root() { leaf("before") }
      val beforeTree = tree(r)
      val e = attempt(DslLayer.renderInto(r.box) {
        box {
          leaf("1")
          DslLayer.child(new FailingDispose) {}
          leaf("2")
          throw new IllegalStateException("boom")
        }
      })
      check(e != null && e.getMessage == "boom", "the failure is rethrown")
      check(e != null && e.getSuppressed.map(_.getMessage).toSeq == Seq("cleanup"), "the cleanup failure is attached to it")
      check(tree(r) == beforeTree && r.box.children.length == 1, "nothing remains attached or in the tree")
      val e2 = attempt(DslLayer.renderInto(r.box) { DslLayer.child(new FailingCompose) {} })
      check(e2 != null && e2.getMessage == "compose" && tree(r) == beforeTree, "a failing compose is rolled back")
    }

    scenario("dispose: children in reverse, then own subscriptions last in, first out (6.5)") {
      val r      = root() {}
      val closed = mutable.ArrayBuffer.empty[String]
      var p: Plain = null
      DslLayer.renderInto(r.box) {
        p = DslLayer.child(new Plain) {
          val self = summon[Plain]
          DslLayer.child(new Plain) { summon[Plain].own(Subscription.onClose(closed += "child 1")) }
          DslLayer.child(new Plain) { summon[Plain].own(Subscription.onClose(closed += "child 2")) }
          self.own(Subscription.onClose(closed += "own 1"))
          self.own(Subscription.onClose(throw new IllegalStateException("own 2 fails")))
          self.own(Subscription.onClose(closed += "own 3"))
        }
      }
      val e = attempt(Runtime.unmount(p))
      line(s"  closed ${closed.mkString(", ")}")
      check(closed.toSeq == Seq("child 2", "child 1", "own 3", "own 1"), "order: child 2, child 1, own 3, own 1")
      check(e != null && e.getMessage == "own 2 fails", "a failing cleanup does not stop the next and is thrown at the end")
      check(attempt(p.own(Subscription.empty)).isInstanceOf[IllegalStateException], "a released component refuses new subscriptions")
    }

    scenario("batch: the writes of a handler reach a text once (9.4, ADR-UI10)") {
      val first = Property("Ada")
      val last  = Property("Lovelace")
      val full  = computed { s"${first()} ${last()}" }
      val r     = root() { leaf(full) }
      var m     = mark()
      r.env.dispatch {
        first.set("Grace")
        last.set("Hopper")
      }
      check(count(m, "text") == 1 && texts(r.box) == Seq("Grace Hopper"), "two writes in a handler, one text write")
      m = mark()
      first.set("Ada")
      last.set("Lovelace")
      check(count(m, "text") == 2, "without a batch, two text writes")
    }

    scenario("a plain value registers nothing (8.4, D4)") {
      var s: Leaf = null
      var h: Leaf = null
      val p       = Property("held")
      root() {
        s = leaf("static")
        h = leaf(p)
      }
      check(s.ownedCount == 0, "a plain text owns no subscription")
      check(h.ownedCount == 1, "a holder owns one")
    }

    scenario("release: nothing reaches a released subtree (M1, M2)") {
      val p      = Property("a")
      var b: Box = null
      root() { b = box { leaf(p); when(p.map(_ == "a")) { leaf("is a") } } }
      var m = mark()
      Runtime.unmount(b)
      check(count(m, "detach") == 1, "one native detach for the whole subtree")
      m = mark()
      p.set("b")
      check(since(m).isEmpty, "a write after the release reaches nothing")
    }

    scenario("thread guard: structure changes off the UI thread are refused (T3)") {
      val r = root() {}
      r.dispatcher.onUiThread = false
      val e = attempt(DslLayer.renderInto(r.box) { leaf("x") })
      check(e.isInstanceOf[IllegalStateException] && texts(r.box).isEmpty, "a mount off the UI thread is refused")
      val r2 = root(checkThreads = false) {}
      r2.dispatcher.onUiThread = false
      check(attempt(DslLayer.renderInto(r2.box) { leaf("y") }) == null, "with the guard off it is allowed")
    }

    scenario("adoption: nodes that exist already are bound, not created (6.4)") {
      val screenNode = new HNode("screen", 0)
      val boxNode    = new HNode("box", 1, prerendered = true)
      val a          = new HNode("leaf", 2, prerendered = true)
      val b          = new HNode("leaf", 3, prerendered = true)
      a.text = "A"
      b.text = "B"
      screenNode.append(boxNode)
      boxNode.append(a)
      boxNode.append(b)
      val env = new UiEnvironment(new HeadlessDispatcher, LoggingErrors)
      val m   = mark()
      val hydrated = DslLayer.root(new Box, new Screen(screenNode), env) {
        leaf("A")
        leaf("B")
      }
      check(count(m, "create") == 0 && count(m, "attach") == 0 && count(m, "adopt") == 3, "three nodes adopted, none created")
      check(hydrated.node eq boxNode, "the root is bound to the existing node")
      val m2 = mark()
      DslLayer.renderInto(hydrated) { leaf("C") }
      check(
        count(m2, "create") == 1 && count(m2, "attach") == 1 && boxNode.kids.map(_.text).toSeq == Seq("A", "B", "C"),
        "afterwards new nodes are created and attached"
      )
    }

    scenario("compile-time rules (8.2, D3) and the ergonomics of the statements") {
      val r = root() {}
      given AbstractComponent = r.box
      val mode = Property(1)
      val comp = Property[AbstractComponent](new Leaf("c"))
      val data = Property[Seq[(Int, String)]](Seq(1 -> "a"))
      check(typeCheckErrors("box { spacing(4) }").isEmpty, "spacing compiles inside a box")
      check(typeCheckErrors("frame { spacing(4) }").nonEmpty, "spacing does not compile inside a frame")
      check(typeCheckErrors("leaf(42)").nonEmpty, "a text is a String or a holder of one (TextValue)")
      line(s"  dynamic(mode)(m => leaf(m.toString)) compiles: ${typeCheckErrors("dynamic(mode)(m => leaf(m.toString))").isEmpty}")
      line(s"  dynamic(comp) compiles: ${typeCheckErrors("dynamic(comp)").isEmpty}")
      line(s"  dynamic(comp)(c => leaf(\"x\")) compiles: ${typeCheckErrors("""dynamic(comp)(c => leaf("x"))""").isEmpty}")
      line(s"  foreach(data, _._1)(...) compiles: ${typeCheckErrors("foreach(data, _._1)(item => leaf(item.map(_._2)))").isEmpty}")
    }
