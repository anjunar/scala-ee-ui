package com.anjunar.scalaee.ui.testkit.conformance

import com.anjunar.scalaee.property.{computed, ListProperty, Property}
import com.anjunar.scalaee.ui.component.*
import com.anjunar.scalaee.ui.context.Context
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.statement.*
import com.anjunar.scalaee.ui.testkit.ManualDispatcher
import com.anjunar.scalaee.ui.testkit.headless.*

import scala.compiletime.testing.typeCheckErrors

/** The scenarios of 18.2 that need the headless backend itself: a child the backend pins during a reorder, a detached
  * root with a native place of its own, adoption of prerendered nodes (6.4), the exact counts of B-UI2 (17.2), and the
  * compile-time rules of the DSL (8.2, 18.4).
  */
object HeadlessScenarios:

  final case class Root(screen: Screen, box: Box, environment: UiEnvironment, dispatcher: ManualDispatcher)

  def root(body: Box ?=> Unit): Root =
    val dispatcher  = new ManualDispatcher
    val environment = new UiEnvironment(dispatcher, new RecordingErrors)
    val screen      = new Screen
    Root(screen, DslLayer.root(new Box, screen, environment)(body), environment, dispatcher)

  def texts(b: HComponent): Seq[String] = b.node.kids.map(_.text)

  def run(c: Conformance): Unit =
    import c.*
    import Headless.{count, mark, since}

    group("Headless backend")

    plain("reorder: the fewest native moves, around a child the backend pins (6.5)") {
      var p: PinBox = null
      root { p = pinBox((0 until 6).foreach(i => leaf(i.toString))) }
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

    plain("detached children: lifecycle and context through the owner, outside its physical children (6.2)") {
      var owner: Box = null
      val theme      = Context.create[String]("theme")
      root { owner = box { theme.provide("dark"); leaf("x") } }
      val place = new HNode("cell", 99)
      place.slotNames = Vector("graphic")
      place.slotValues = Array(null)
      val item     = Property("row 1")
      var injected = ""
      val content = DslLayer.detached(new SlotComponent("graphic", () => place.slot("graphic"), v => place.setSlot("graphic", v)), owner) {
        injected = theme.require
        leaf(item)
      }
      check(texts(owner) == Seq("x"), "the owner's physical children are unchanged")
      check(place.slot("graphic").nn.text == "row 1" && injected == "dark", "the content shows row 1 and finds the owner's context")
      var m = mark()
      item.set("row 2")
      check(count(m, "create") == 0 && count(m, "text") == 1, "another item in bound content is one write")
      check(owner.detachedChildren.length == 1, "the owner holds one detached child")
      val e = attempt(DslLayer.detached(new Plain, owner)(leaf("lost")))
      check(e.isInstanceOf[IllegalStateException] && texts(owner) == Seq("x"), "a virtual detached root that is no slot is refused (F2)")
      Runtime.unmount(owner)
      check(content.isDisposed && place.slot("graphic") == null, "releasing the owner releases the detached subtree and empties its place")
      m = mark()
      item.set("row 3")
      check(since(m).isEmpty, "nothing listens after the release")
    }

    // ------------------------------------------------------------------------------------------------ adoption
    group("Adoption (6.4, 7.6)")

    def prerendered(): (HNode, HNode) =
      val screenNode = new HNode("screen", 0)
      val boxNode    = new HNode("box", 101, prerendered = true)
      screenNode.append(boxNode)
      Seq("A" -> 102, "B" -> 103, "C" -> 104).foreach { (text, n) =>
        val leafNode = new HNode("leaf", n, prerendered = true)
        leafNode.text = text
        boxNode.append(leafNode)
      }
      (screenNode, boxNode)

    def hydrate[A](body: => A): (A, Hydration) =
      val session = new Hydration
      Headless.hydration = session
      try (body, session)
      finally session.complete()

    def environment() = new UiEnvironment(new ManualDispatcher, new RecordingErrors)

    plain("adoption: a host with existing nodes hands them out in order") {
      val (screenNode, boxNode) = prerendered()
      val m = mark()
      val (hydrated, session) = hydrate {
        DslLayer.root(new Box, new Screen(screenNode, server = true), environment()) {
          leaf("A")
          leaf("B")
          leaf("C")
        }
      }
      check(count(m, "adopt") == 4 && count(m, "create") == 0 && count(m, "attach") == 0, "four nodes adopted, none created or attached")
      check(hydrated.node eq boxNode, "the root is bound to the existing node")
      check(session.faults.isEmpty, "no fault")
    }

    plain("adoption: after completion nothing is adopted; what was not claimed is a fault") {
      val (screenNode, boxNode) = prerendered()
      val (hydrated, session) = hydrate {
        DslLayer.root(new Box, new Screen(screenNode, server = true), environment()) {
          leaf("A")
          leaf("B")
        }
      }
      check(session.faults.toSeq == Seq("not claimed: screen > box[0] > leaf[2]"), "the third leaf was not claimed")
      val m = mark()
      DslLayer.renderInto(hydrated)(leaf("D"))
      check(count(m, "adopt") == 0 && count(m, "create") == 1 && boxNode.kids.map(_.text) == Seq("A", "B", "C", "D"), "afterwards a new node is created")
    }

    plain("adoption: a mismatch is reported with its path; a boundary builds its range anew, a created host adopts nothing") {
      val screenNode = new HNode("screen", 0)
      val boxNode    = new HNode("box", 101, prerendered = true)
      val wrapper    = new HNode("boundary", 102, prerendered = true)
      val first      = new HNode("leaf", 103, prerendered = true)
      val wrong      = new HNode("leaf", 104, prerendered = true)
      val after      = new HNode("leaf", 105, prerendered = true)
      first.text = "1"
      wrong.text = "wrong"
      after.text = "after"
      screenNode.append(boxNode)
      boxNode.append(wrapper)
      boxNode.append(after)
      wrapper.append(first)
      wrapper.append(wrong)
      var b: Boundary = null
      val m = mark()
      val (_, session) = hydrate {
        DslLayer.root(new Box, new Screen(screenNode, server = true), environment()) {
          b = boundary {
            leaf("1")
            box(leaf("2"))
          }
          leaf("after")
        }
      }
      check(session.faults.toSeq == Seq("expected box, found screen > box[0] > boundary[0] > leaf[1]"), "the fault names the path")
      check(b.node eq wrapper, "the boundary keeps its server node")
      check(wrapper.render.startsWith("s:boundary#102[leaf#") && !wrapper.render.contains("s:leaf"), s"and builds its range anew: ${wrapper.render}")
      check(boxNode.kids.map(_.number) == Seq(102, 105) && count(m, "adopt") == 4, "outside the boundary the server's nodes stay adopted")
    }

    plain("adoption: a mismatch outside a boundary fails the mount") {
      val (screenNode, _) = prerendered()
      val (e, session) = hydrate {
        attempt(DslLayer.root(new Box, new Screen(screenNode, server = true), environment())(box(leaf("x"))))
      }
      line(s"  ${describe(e)}")
      check(e.isInstanceOf[HydrationMismatch] && session.faults.headOption.contains("expected box, found screen > box[0] > leaf[0]"), "the mismatch is thrown with its path")
    }

    // ---------------------------------------------------------------------------------------------- B-UI2 (17.2)
    group("Targeted updates, as counts (B-UI2)")

    plain("B-UI2: a holder bound to k native properties, a handler's five writes, a write that nets out, a plain value") {
      val shared                = Property("s")
      val parts                 = (1 to 5).map(i => Property(i))
      val total                 = computed(parts.map(_()).sum.toString)
      var go: Button            = null
      var plainLeaf: Leaf       = null
      root {
        leaf(shared)
        leaf(shared)
        leaf(shared)
        leaf(total)
        plainLeaf = leaf("plain")
        go = button("five")(onActivate(parts.foreach(_.modify(_ * 10))))
      }
      var m = mark()
      shared.set("t")
      check(count(m, "text") == 3 && since(m).size == 3, "a holder bound to three properties: three writes, nothing else")
      m = mark()
      go.activate()
      check(count(m, "text") == 1 && since(m).last.endsWith(" = \"150\""), "a handler writing five holders: one write, with the net value")
      m = mark()
      Property.batch {
        shared.set("u")
        shared.set("t")
      }
      check(since(m).isEmpty, "a write that leaves the net value equal: none")
      check(plainLeaf.ownedCount == 0, "a plain value: no listener")
    }

    plain("B-UI2: when changes: the mounts and unmounts of its branch, nothing outside it") {
      val flag = Property(false)
      root {
        leaf("before")
        when(flag) { leaf("1"); box(leaf("2")) }
        leaf("after")
      }
      var m = mark()
      flag.set(true)
      check(since(m).forall(op => op.startsWith("create") || op.startsWith("attach") || op.startsWith("text")) &&
        count(m, "create") == 3 && count(m, "attach") == 3, "three nodes created and attached")
      m = mark()
      flag.set(false)
      check(since(m).size == 2 && count(m, "detach") == 2, "two topmost nodes detached")
    }

    plain("B-UI2: a list of 10,000 rows: an insert, a move, a sort, a keyed change") {
      val n    = 10000
      val list = ListProperty.from(0 until n)
      Headless.quiet = true
      var rows: Box = null
      root { rows = box(foreach(list)(i => box { leaf(i.toString); leaf("x") })) }
      Headless.quiet = false
      var m = mark()
      list.insert(5000, -1)
      check(count(m, "create") == 3 && count(m, "attach") == 3 && count(m, "detach") == 0 && count(m, "move") == 0, "an insert: the row's own three nodes, three attaches")
      check(rows.node.kids(5000).kids.head.text == "-1" && rows.node.kids.length == n + 1, "in its place")
      m = mark()
      list.move(10, 9000)
      check(since(m).size == 1 && count(m, "move") == 1, "Moved: one moveChild for the row's one native node; nothing else")
      m = mark()
      val reversed = list.snapshot.take(20).reverse ++ list.snapshot.drop(20)
      val position = reversed.zipWithIndex.toMap
      list.sortInPlace()(using Ordering.by[Int, Int](position))
      line(s"  a sort that reverses the first 20 rows: ${count(m, "move")} moves, ${count(m, "create")} created")
      check(count(m, "move") == 19 && count(m, "create") == 0 && count(m, "detach") == 0, "Permuted: the rows outside the longest run are moved, nothing rebuilt")
      val keyed = Property((0 until 100).map(i => i -> s"v$i"))
      Headless.quiet = true
      root(foreach(keyed, (e: (Int, String)) => e._1)(e => leaf(e.map(_._2))))
      Headless.quiet = false
      m = mark()
      keyed.set(keyed.get.updated(50, 50 -> "changed"))
      check(since(m).size == 1 && count(m, "text") == 1, "keyed: a key remains and its value changes: one write, the component stays")
    }

    plain("B-UI2: a recycled cell in bound mode: one write per bound property that differs, no mount (B-UI8)") {
      val items = ListProperty.from((0 until 100).map(i => s"row $i"))
      var l: HList[String] = null
      // A cell's place takes one node, as a toolkit's cell graphic does; the row is a box with a bound and a fixed text.
      root { l = list(items, 10)(cellBound((v: com.anjunar.scalaee.property.ReadOnlyProperty[String]) => box { leaf(v); leaf("fixed") })) }
      val m = mark()
      l.scrollTo(1)
      check(count(m, "text") == 10 && count(m, "create") == 0 && count(m, "attach") == 0, "ten cells move by one row: ten writes, nothing built")
    }

    // -------------------------------------------------------------------------------------- compile-time rules
    group("Compile-time rules (8.2, 18.4)")

    plain("the DSL refuses at compile time what the toolkit cannot take, and the statements' ergonomics") {
      val r = root {}
      given AbstractComponent = r.box
      val mode = Property(1)
      val comp = Property[AbstractComponent](new Leaf("c"))
      val data = Property[Seq[(Int, String)]](Seq(1 -> "a"))
      check(typeCheckErrors("box { spacing(4) }").isEmpty, "spacing compiles inside a box")
      check(typeCheckErrors("frame { spacing(4) }").nonEmpty, "spacing does not compile inside a frame")
      check(typeCheckErrors("box { top { leaf(\"x\") } }").nonEmpty, "a slot outside a frame does not compile")
      check(typeCheckErrors("box { cell((v: String) => leaf(v)) }").nonEmpty, "a cell outside a list does not compile")
      check(typeCheckErrors("leaf(42)").nonEmpty, "a text is a String, a message or a holder of one (TextValue)")
      check(typeCheckErrors("leaf(Property(42))").nonEmpty, "and not a holder of a number")
      check(typeCheckErrors("dynamic(mode)(m => leaf(m.toString))").isEmpty, "dynamic with a block compiles")
      check(typeCheckErrors("dynamic(comp)").isEmpty, "dynamic of a holder of components compiles")
      check(typeCheckErrors("""dynamic(comp)(c => leaf("x"))""").nonEmpty, "the block form over components does not (F3, kept)")
      check(typeCheckErrors("foreach(data, _._1)(item => leaf(item.map(_._2)))").isEmpty, "the keyed form infers its types")
    }
