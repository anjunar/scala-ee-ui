package com.anjunar.scalaee.ui.testkit.conformance

import com.anjunar.scalaee.property.{computed, ListProperty, MapProperty, Property, SetProperty, Subscription}
import com.anjunar.scalaee.ui.component.*
import com.anjunar.scalaee.ui.context.Context
import com.anjunar.scalaee.ui.dsl.{DslLayer, DslScopeException}
import com.anjunar.scalaee.ui.i18n.*
import com.anjunar.scalaee.ui.statement.*
import com.anjunar.scalaee.ui.testkit.{NativeTree, RootOptions}
import com.anjunar.scalaee.ui.text.TextValue

import scala.collection.mutable
import scala.concurrent.{ExecutionContext, Future}
import scala.concurrent.duration.*

/** The scenarios of 18.2 that every backend runs through its probe (Tier 0 on the headless backend, Tier 1 on the
  * others). They assert what the probe reads back from the toolkit, and the native operations in the journal's
  * vocabulary where their order is the point.
  */
object Scenarios:

  def run(c: Conformance): Unit =
    import c.*

    // ------------------------------------------------------------------------------------------------- lifecycle
    group("Lifecycle")

    scenario("mount order: entered, attached, composed, afterCompose; a virtual child's children land in the host (6.5)") {
      p ?=>
      import p.{*, given}
      val events      = mutable.ArrayBuffer.empty[String]
      var seenInBlock = NativeTree("")
      box {
        seenInBlock = snapshot()
        leaf("in block")
      }
      // The root is a box too: the tree holds one node of the root's kind, still empty (the backend names the kind).
      check(
        seenInBlock.children.map(_.kind) == Seq(seenInBlock.kind) && seenInBlock.children.head.children.isEmpty,
        "a box's node is in the tree before its block runs"
      )
      DslLayer.renderInto(root) {
        DslLayer.child(new Traced("outer", events, {
          leaf("1")
          DslLayer.child(new Traced("inner", events, leaf("2"))) {}
        })) {}
      }
      events.foreach(e => line(s"  event $e"))
      check(
        events.toSeq == Seq(
          "compose outer: bound true, parent Box",
          "compose inner: bound true, parent Traced",
          "afterCompose inner",
          "afterCompose outer"
        ),
        "composed after being entered, children before the parent's afterCompose"
      )
      check(snapshot().texts == Seq("", "1", "2"), "the virtual components' leaves are in the root, in order")
    }

    scenario("a failure in compose rolls back; a cleanup failure is attached to it (6.5)") { p ?=>
      import p.{*, given}
      leaf("before")
      val before = snapshot()
      val e = attempt(DslLayer.renderInto(root) {
        box {
          leaf("1")
          DslLayer.child(new FailingDispose) {}
          leaf("2")
          throw new IllegalStateException("boom")
        }
      })
      check(e != null && e.getMessage == "boom", "the failure is rethrown")
      check(e != null && e.getSuppressed.map(_.getMessage).toSeq == Seq("cleanup"), "the cleanup failure is attached to it")
      check(snapshot() == before && root.children.length == 1, "nothing stays attached or in the tree")
      val held = Property("held")
      val e2   = attempt(DslLayer.renderInto(root)(DslLayer.child(new FailingCompose(leaf(held))) {}))
      check(e2 != null && e2.getMessage == "compose" && snapshot() == before, "a failing compose() is rolled back")
      val m = journal.mark()
      held.set("later")
      check(journal.since(m).isEmpty, "and nothing it subscribed listens")
    }

    scenario("unmount order: one detach, children in reverse, subscriptions last in, first out (6.5, M2)") { p ?=>
      import p.{*, given}
      val closed      = mutable.ArrayBuffer.empty[String]
      var h: Holder   = null
      var b: AbstractComponent = null
      DslLayer.renderInto(root) {
        b = box {
          h = DslLayer.child(new Holder) {
            val self = summon[Holder]
            DslLayer.child(new Holder) { summon[Holder].own(Subscription.onClose(closed += "child 1")) }
            DslLayer.child(new Holder) { summon[Holder].own(Subscription.onClose(closed += "child 2")) }
            leaf("x")
            self.own(Subscription.onClose(closed += "own 1"))
            self.own(Subscription.onClose(throw new IllegalStateException("own 2 fails")))
            self.own(Subscription.onClose(closed += "own 3"))
          }
          leaf("y")
        }
      }
      val m = journal.mark()
      val e = attempt(Runtime.unmount(b))
      line(s"  closed ${closed.mkString(", ")}")
      check(journal.count(m, "detach") == 1, "the subtree's topmost node is detached as one operation")
      check(closed.toSeq == Seq("child 2", "child 1", "own 3", "own 1"), "order: child 2, child 1, own 3, own 1")
      check(e != null && e.getMessage == "own 2 fails", "a failing cleanup does not stop the next and is thrown at the end")
    }

    scenario("dispose twice does nothing; a released component refuses DSL calls (6.5)") { p ?=>
      import p.{*, given}
      val b = box(leaf("x"))
      Runtime.unmount(b)
      check(b.isDisposed && !b.isBound, "released")
      check(attempt(b.dispose()) == null, "a second dispose does nothing")
      check(attempt(DslLayer.renderInto(b)(leaf("y"))).isInstanceOf[IllegalStateException], "renderInto a released component throws")
      check(attempt(leaf("z")(using TextValue.string, b)).isInstanceOf[IllegalStateException], "a child of a released component throws")
      check(attempt(b.own(Subscription.empty)).isInstanceOf[IllegalStateException], "own on a released component throws")
    }

    // ----------------------------------------------------------------------------------------------- composition
    group("Composition")

    scenario("position: the logical order becomes the physical order through virtual components (6.3)") { p ?=>
      import p.{*, given}
      val flag  = Property(true)
      val items = ListProperty("C1", "C2")
      leaf("A")
      when(flag)(leaf("B"))
      foreach(items)(v => leaf(v))
      leaf("D")
      line(s"  tree ${snapshot()}")
      check(snapshot().texts == Seq("A", "B", "C1", "C2", "D"), "physical order A B C1 C2 D")
      check(root.children.length == 4, "four logical children")
      flag.set(false)
      check(snapshot().texts == Seq("A", "C1", "C2", "D"), "when false removes B only")
      flag.set(true)
      check(snapshot().texts == Seq("A", "B", "C1", "C2", "D"), "when true puts B back between A and C1")
      items.clear()
      flag.set(false)
      items.add("C3")
      check(snapshot().texts == Seq("A", "C3", "D"), "an empty foreach after an empty when inserts before D")
    }

    scenario("position: a when inside a foreach inside a when, with insertions in the middle (6.3)") { p ?=>
      import p.{*, given}
      val outer = Property(true)
      val rows  = ListProperty("r1", "r2")
      val inner = Property(false)
      leaf("start")
      when(outer) {
        foreach(rows) { v =>
          leaf(v)
          when(inner)(leaf(v + "+"))
        }
      }
      leaf("end")
      check(snapshot().texts == Seq("start", "r1", "r2", "end"), "start r1 r2 end")
      inner.set(true)
      check(snapshot().texts == Seq("start", "r1", "r1+", "r2", "r2+", "end"), "each inner when inserts after its row")
      rows.insert(1, "rX")
      check(snapshot().texts == Seq("start", "r1", "r1+", "rX", "rX+", "r2", "r2+", "end"), "an inserted row lands between")
      outer.set(false)
      check(snapshot().texts == Seq("start", "end"), "the outer when removes everything inside")
      outer.set(true)
      check(snapshot().texts == Seq("start", "r1", "r1+", "rX", "rX+", "r2", "r2+", "end"), "and builds it again")
    }

    scenario("position: a foreign child in a foreach; nodes follow the children list (6.3, F8)") { p ?=>
      import p.{*, given}
      val list = ListProperty("a", "b")
      val rows = foreach(list)(v => leaf(v))
      DslLayer.renderInto(rows)(leaf("X"))
      list.add("c")
      list.removeAt(0)
      list.insert(2, "d")
      def logical(c: AbstractComponent): Seq[String] =
        c.children.flatMap(child => child.hostNodeOption.fold(logical(child))(_ => Seq(snapshot(child).text)))
      line(s"  logical ${logical(rows).mkString(" ")}, physical ${snapshot().texts.mkString(" ")}")
      check(snapshot().texts == logical(rows), "the physical order is the order of the children list")
    }

    slotScenario(c)

    scenario("a host rejects a child it cannot take, with a message that names both (6.2)") { p ?=>
      import p.{*, given}
      val text = leaf("text")
      val e    = attempt(leaf("inner")(using TextValue.string, text))
      line(s"  ${describe(e)}")
      check(e.isInstanceOf[IllegalArgumentException] && e.getMessage.contains("Leaf") && snapshot().texts == Seq("text"),
        "a leaf refuses a child, and the message names it and the child")
    }

    scenario("move: nodes move, the component keeps its children, subscriptions and state; context is checked (6.5)") {
      p ?=>
      import p.{*, given}
      val label           = Property("a")
      var a: AbstractComponent = null
      var b1: AbstractComponent = null
      var b2: AbstractComponent = null
      var pair: Condition = null
      b1 = box {
        a = leaf(label)
        leaf("b")
        pair = when(Property(true)) { leaf("p"); leaf("q") }
      }
      b2 = box(leaf("c"))
      val owned = a.ownedSubscriptions
      var m     = journal.mark()
      Runtime.move(a, b2, 1)
      check(snapshot(b1).texts == Seq("b", "p", "q") && snapshot(b2).texts == Seq("c", "a"), "to another host")
      // A backend detaches the node and attaches it to the other host, or moves it there in one native step (the
      // browser keeps focus and selection that way, docs/ui2/plan.md D6); it never makes a new node.
      val detached = journal.count(m, "detach") == 1 && journal.count(m, "attach") == 1 && journal.count(m, "move") == 0
      val oneStep  = journal.count(m, "move") == 1 && journal.count(m, "detach") == 0 && journal.count(m, "attach") == 0
      check(journal.count(m, "create") == 0 && (detached || oneStep), "no new node: one detach and one attach, or one native move")
      check(a.isBound && a.parent.contains(b2) && a.ownedSubscriptions == owned, "the same component, bound, with its subscriptions")
      label.set("a'")
      check(snapshot(b2).texts == Seq("c", "a'"), "and its binding still writes its node")
      m = journal.mark()
      Runtime.move(a, b2, 0)
      check(snapshot(b2).texts == Seq("a'", "c") && journal.count(m, "move") == 1, "within one host: one native move")
      Runtime.move(pair, b2, 1)
      check(snapshot(b1).texts == Seq("b") && snapshot(b2).texts == Seq("a'", "p", "q", "c"), "a virtual component moves its nodes in order")
      val theme                  = Context.create[String]("theme")
      var x: AbstractComponent   = null
      var light: AbstractComponent = null
      DslLayer.renderInto(root) {
        box { theme.provide("dark"); x = leaf("x") }
        light = box(theme.provide("light"))
      }
      val before = snapshot()
      val e      = attempt(Runtime.move(x, light, 0))
      check(e.isInstanceOf[IllegalArgumentException] && snapshot() == before, "a move across context values is refused")
    }

    scenario("context: provide and inject through virtual components and slots; a missing value names its key (6.9)") {
      p ?=>
      import p.{*, given}
      val theme     = Context.create[String]("theme")
      val density   = Context.create[Int]("density")
      val seen      = mutable.ArrayBuffer.empty[String]
      val show      = Property(true)
      theme.provide("dark")(using root)
      box {
        density.provide(2)
        when(show) {
          seen += s"when: ${theme.inject.getOrElse("-")} ${density.inject.getOrElse(0)}"
          foreach(ListProperty("r"))(_ => seen += s"row: ${theme.require}")
        }
      }
      slots.foreach { s =>
        import s.*
        frame(top(seen += s"slot: ${theme.require}"))
      }
      seen.foreach(s => line(s"  $s"))
      check(seen.take(2).toSeq == Seq("when: dark 2", "row: dark"), "found through virtual components")
      check(slots.isEmpty || seen.contains("slot: dark"), "found through a slot")
      val e = attempt(density.require(using root))
      line(s"  ${describe(e)}")
      check(e.isInstanceOf[NoSuchElementException] && e.getMessage.contains("Context(density)"), "a missing value fails with its name")
    }

    // ---------------------------------------------------------------------------------------------- control flow
    group("Control flow")

    scenario("when and whenElse: tear down before build; a change and its reversal in one batch mount nothing (6.7)") {
      p ?=>
      import p.{*, given}
      val flag = Property(true)
      whenElse(flag)(leaf("yes"))(leaf("no"))
      var m = journal.mark()
      flag.set(false)
      val ops    = journal.since(m)
      val detach = ops.indexWhere(_.startsWith("detach"))
      val create = ops.indexWhere(_.startsWith("create"))
      check(detach >= 0 && create > detach, "the detach of 'yes' comes before the create of 'no'")
      check(snapshot().texts == Seq("no"), "shows 'no'")
      m = journal.mark()
      Property.batch {
        flag.set(true)
        flag.set(false)
      }
      check(journal.since(m).isEmpty, "true and back to false in one batch: nothing")
    }

    scenario("foreach applies the five steps of Property, and several in one change (6.7, Prop. 7.3)") { p ?=>
      import p.{*, given}
      val list = ListProperty("a", "b", "c", "d", "e")
      list.onChange(change => line(s"  change ${change.steps.map(stepName).mkString(" ")}"))
      leaf("<")
      foreach(list)(v => leaf(v))
      leaf(">")
      def shown                 = snapshot().texts
      def expected: Seq[String] = "<" +: list.snapshot :+ ">"
      var m                     = journal.mark()
      list.add("f")
      check(shown == expected && journal.count(m, "create") == 1, "Inserted: one row mounted, before '>'")
      m = journal.mark()
      list.removeAt(1)
      check(shown == expected && journal.count(m, "create") == 0 && journal.count(m, "detach") == 1, "Removed: one row unmounted")
      m = journal.mark()
      list.update(0, "x")
      check(shown == expected && journal.count(m, "create") == 1 && journal.count(m, "detach") == 1, "Replaced: unmounted and mounted in place")
      m = journal.mark()
      list.move(0, 3)
      check(shown == expected && journal.count(m, "create") == 0 && journal.count(m, "move") == 1, "Moved: one native move, nothing rebuilt")
      m = journal.mark()
      list.sortInPlace()
      check(shown == expected && journal.count(m, "create") == 0, s"Permuted: sorted with ${journal.count(m, "move")} moves, nothing rebuilt")
      Property.batch {
        list.add("z")
        list.removeAt(0)
        list.move(0, 2)
      }
      check(shown == expected, "three steps in one delivery, each index after the step before")
      list.clear()
      check(shown == Seq("<", ">"), "clear")
    }

    scenario("foreach and setAll: a reload with few differences rebuilds only those rows (6.7, 9.3, Prop. 7.4)") { p ?=>
      import p.{*, given}
      val list = ListProperty("a", "b", "c", "d", "e")
      list.onChange(change => line(s"  change ${change.steps.map(stepName).mkString(" ")}"))
      foreach(list)(v => leaf(v))
      var m = journal.mark()
      list.setAll(Seq("a", "b", "x", "d", "e", "f"))
      check(snapshot().texts == Seq("a", "b", "x", "d", "e", "f"), "the rows show the new list")
      check(journal.count(m, "create") == 2 && journal.count(m, "detach") == 1, "one row replaced, one added: two created, one removed")
      m = journal.mark()
      list.setAll(Seq("q", "r"))
      check(snapshot().texts == Seq("q", "r") && journal.count(m, "detach") == 6, "a list with nothing in common is rebuilt")
    }

    scenario("foreachIndexed: the index holders follow insertions, removals and moves (6.7)") { p ?=>
      import p.{*, given}
      val list = ListProperty("a", "b", "c")
      foreachIndexed(list)((v, i) => leaf(i.map(n => s"$n:$v")))
      check(snapshot().texts == Seq("0:a", "1:b", "2:c"), "0:a 1:b 2:c")
      var m = journal.mark()
      list.removeAt(0)
      check(snapshot().texts == Seq("0:b", "1:c") && journal.count(m, "create") == 0, "a removal renumbers without rebuilding")
      m = journal.mark()
      list.insert(0, "z")
      check(snapshot().texts == Seq("0:z", "1:b", "2:c") && journal.count(m, "create") == 1, "an insertion renumbers, one row created")
      m = journal.mark()
      list.move(2, 0)
      check(snapshot().texts == Seq("0:c", "1:z", "2:b") && journal.count(m, "create") == 0, "a move renumbers, nothing rebuilt")
    }

    scenario("keyed foreach: a key that remains keeps its component; sets and maps render keyed (6.7)") { p ?=>
      import p.{*, given}
      val data = Property[Seq[(Int, String)]](Seq(1 -> "a", 2 -> "b", 3 -> "c"))
      val rows = foreach(data, (e: (Int, String)) => e._1)(item => leaf(item.map(_._2)))
      val before = rows.children
      check(snapshot().texts == Seq("a", "b", "c"), "a b c")
      var m = journal.mark()
      data.set(Seq(3 -> "C", 1 -> "a", 4 -> "d"))
      check(snapshot().texts == Seq("C", "a", "d"), "order and values follow the source")
      check((rows.children(0) eq before(2)) && (rows.children(1) eq before(0)), "keys 3 and 1 keep their components")
      check(journal.count(m, "create") == 1 && journal.count(m, "detach") == 1, "one row created, one removed")
      val e = attempt(data.set(Seq(1 -> "x", 1 -> "y")))
      line(s"  duplicate keys: ${describe(e)}")
      check(e != null, "duplicate keys are refused")
      DslLayer.renderInto(root) {
        val tags = SetProperty("red", "green")
        val set  = box(foreach(tags)(t => leaf(t)))
        tags.add("blue")
        tags.remove("red")
        check(snapshot(set).texts == Seq("green", "blue"), "a set: one row per element, in insertion order")
        val prices = MapProperty("tea" -> 3, "cake" -> 4)
        val map    = box(foreach(prices)((k, v) => leaf(v.map(n => s"$k $n"))))
        val first  = map.children.head.children.head
        m = journal.mark()
        prices.put("tea", 5)
        check(snapshot(map).texts == Seq("tea 5", "cake 4") && journal.count(m, "create") == 0, "a map: a new value for a key is one write")
        check(map.children.head.children.head eq first, "and the key keeps its row")
      }
    }

    scenario("dynamic: the old content is released before the new is built (6.7)") { p ?=>
      import p.{*, given}
      val mode = Property(1)
      dynamic(mode)(n => leaf(s"mode $n"))
      val m = journal.mark()
      mode.set(2)
      val ops = journal.since(m)
      check(ops.indexWhere(_.startsWith("detach")) < ops.indexWhere(_.startsWith("create")), "the old content is detached before the new is created")
      check(snapshot().texts == Seq("mode 2"), "mode 2 in the same place")
      val first  = new Holder
      val second = new Holder
      val holder = Property[AbstractComponent](first)
      dynamic(holder)
      holder.set(second)
      check(first.isDisposed && second.isBound, "a holder of components swaps the component itself")
    }

    scenario("releasing a statement releases everything it mounted (6.7, M1)") { p ?=>
      import p.{*, given}
      val flag  = Property(true)
      val list  = ListProperty("a", "b")
      val text  = Property("t")
      val cond  = when(flag) { leaf(text); foreach(list)(v => leaf(v)) }
      var m     = journal.mark()
      Runtime.unmount(cond)
      check(journal.count(m, "detach") == 3 && snapshot().texts.isEmpty, "its three nodes are detached")
      m = journal.mark()
      flag.set(false)
      list.add("c")
      text.set("u")
      check(journal.since(m).isEmpty, "and nothing it registered reacts")
    }

    // --------------------------------------------------------------------------------------------------- binding
    group("Binding")

    scenario("one way: one listener and one write per change; a plain value registers nothing (9.1, D4)") { p ?=>
      import p.{*, given}
      val held = Property("held")
      val s    = leaf("static")
      val h    = leaf(held)
      check(s.ownedSubscriptions == 0, "a plain text owns no subscription")
      check(h.ownedSubscriptions == 1, "a holder owns one")
      val m = journal.mark()
      held.set("changed")
      check(journal.since(m).size == 1 && journal.count(m, "text") == 1, "a change is one native write")
      Runtime.unmount(h)
      val m2 = journal.mark()
      held.set("again")
      check(journal.since(m2).isEmpty, "the listener is gone after the unmount")
    }

    scenario("a batch: a handler's writes reach a text once, and it sees the old state until it returns (9.4)") { p ?=>
      import p.{*, given}
      val first = Property("Ada")
      val last  = Property("Lovelace")
      val full  = computed(s"${first()} ${last()}")
      var seen  = ""
      val name  = leaf(full)
      val go = button("go") {
        first.set("Grace")
        seen = snapshot(name).text
        last.set("Hopper")
      }
      var m = journal.mark()
      activate(go)
      check(journal.count(m, "text") == 1 && snapshot(name).text == "Grace Hopper", "two writes in a handler, one native write")
      check(seen == "Ada Lovelace", "the handler sees the old native state until it returns")
      m = journal.mark()
      first.set("Ada")
      last.set("Lovelace")
      check(journal.count(m, "text") == 2, "without a batch, two native writes")
    }

    scenario("both ways, on ValueControl: the control adopts the source's value; an edit writes it; nothing echoes (9.2)") {
      p ?=>
      import p.{*, given}
      val model = Property("start")
      val f     = field(model)
      check(snapshot(f).text == "start" && f.value.get == "start", "the control adopts the source's value")
      var m = journal.mark()
      edit(f, "typed")
      check(model.get == "typed", "a native edit writes the source")
      check(journal.count(m, "text") == 0, "nothing echoes back to the widget")
      m = journal.mark()
      model.set("from the model")
      check(snapshot(f).text == "from the model" && journal.count(m, "text") == 1, "a write to the source is one native write")
      Runtime.unmount(f)
      model.set("after")
      check(f.value.get == "from the model", "the binding ends with the control")
    }

    val german = I18nLocale("de")
    val count = 0
    val catalog = MessageCatalog.translations(
      german -> Seq(i18n"Save" -> "Speichern", i18n"$count open" -> "{count} offen")
    )
    val translated = I18nRuntime.managed(
      I18nConfig(new I18nResolver(catalog), Seq(I18nLocale.En, german)),
      I18nLocale.En
    )

    scenario("text: a String, a holder, a message, a holder of messages; a locale change rewrites translations only (9.1)",
      RootOptions(i18n = translated)) { p ?=>
      import p.{*, given}
      val held    = Property("held")
      val count   = 3
      val message = Property(i18n"Save")
      leaf("plain")
      leaf(held)
      leaf(i18n"Save")
      leaf(i18n"$count open")
      leaf(message)
      check(snapshot().texts == Seq("plain", "held", "Save", "3 open", "Save"), "English")
      var m = journal.mark()
      environment.i18n.setLocale(german)
      check(snapshot().texts == Seq("plain", "held", "Speichern", "3 offen", "Speichern"), "German")
      check(journal.count(m, "text") == 3, "three translated texts rewritten, nothing else")
      m = journal.mark()
      message.set(i18n"Cancel")
      check(snapshot().texts.last == "Cancel" && journal.count(m, "text") == 1, "a new message in the holder: one write")
      environment.i18n.setLocale(I18nLocale.En)
    }

    scenario("text: in a tree without catalogues a message is a plain value (9.1)") { p ?=>
      import p.{*, given}
      val l = leaf(i18n"Save")
      check(snapshot(l).text == "Save" && l.ownedSubscriptions == 0, "the source text, no listener")
    }

    // ----------------------------------------------------------------------------------------------------- cells
    group("Cells")

    scenario("cells: declarative content is rebuilt per item, bound content is one write; both go with the list (6.8)") {
      p ?=>
      import p.{*, given}
      cells match
        case None => line("  the backend has no virtualised list")
        case Some(cellProbe) =>
          val items = ListProperty("a", "b", "c", "d", "e")
          var m     = journal.mark()
          val declarative = cellProbe.list(items, 2, CellRenderer.Declarative((v: String) => leaf(v)))
          val bound       = cellProbe.list(items, 2, CellRenderer.Bound((v: com.anjunar.scalaee.property.ReadOnlyProperty[String]) => leaf(v)))
          def shown(list: AbstractComponent) = cellProbe.cellContents(list).map(_.fold("-")(_.text))
          check(shown(declarative) == Seq("a", "b") && shown(bound) == Seq("a", "b"), "both show a and b")
          m = journal.mark()
          cellProbe.scroll(declarative, 2)
          val emptied = journal.since(m).count(op => op.startsWith("slot") && op.endsWith(" = -"))
          check(shown(declarative) == Seq("c", "d") && journal.count(m, "create") == 2 && emptied == 2,
            "declarative: another item empties the cell's place and mounts new content")
          m = journal.mark()
          cellProbe.scroll(bound, 2)
          check(shown(bound) == Seq("c", "d") && journal.count(m, "create") == 0 && journal.count(m, "text") == 2,
            "bound: another item is one write per cell, nothing mounted")
          m = journal.mark()
          items.update(2, "C")
          check(shown(declarative) == Seq("C", "d") && shown(bound) == Seq("C", "d"), "a change of an item in view reaches both")
          check(journal.count(m, "notify") == 2, "each list is told the step, without a diff")
          m = journal.mark()
          items.add("f")
          check(journal.count(m, "create") == 0 && journal.count(m, "text") == 0, "a change outside the view builds nothing")
          cellProbe.scroll(bound, 4)
          check(shown(bound) == Seq("e", "f"), "bound content shows later items")
          cellProbe.scroll(declarative, 5)
          check(shown(declarative) == Seq("f", "-"), "an empty cell shows nothing")
          Runtime.unmount(declarative)
          Runtime.unmount(bound)
          check(declarative.detachedChildren.isEmpty && bound.detachedChildren.isEmpty, "the contents are released with the lists")
          m = journal.mark()
          items.update(4, "E")
          check(journal.since(m).isEmpty, "and nothing listens afterwards")
    }

    // --------------------------------------------------------------------------------------------------- threads
    group("Threads")

    scenario("the guard: a structural operation or a setter off the UI thread throws (T3)") { p ?=>
      import p.{*, given}
      val held = Property("a")
      val text = leaf(held)
      val e    = offUiThread(attempt(DslLayer.renderInto(root)(leaf("x"))))
      check(e.isInstanceOf[IllegalStateException] && snapshot().texts == Seq("a"), "a mount off the UI thread is refused")
      val e2 = offUiThread(attempt(held.set("b")))
      line(s"  ${describe(e2)}")
      check(e2.isInstanceOf[IllegalStateException] && snapshot(text).text == "a", "a bound setter off the UI thread throws")
      held.set("c")
      check(snapshot(text).text == "c", "on the UI thread it writes")
    }

    scenario("without the guard, the same is allowed (T3)", RootOptions(checkThreads = false)) { p ?=>
      import p.{*, given}
      check(offUiThread(attempt(DslLayer.renderInto(root)(leaf("y")))) == null, "a mount off the UI thread is allowed")
    }

    scenario("the dispatcher: runLater runs later, in a batch; timers stop with their component; time is virtual (10.1, T5)") {
      p ?=>
      import p.{*, given}
      val ticks = Property(0)
      val shown = leaf(ticks.map(_.toString))
      var m     = journal.mark()
      UiThread.runLater {
        ticks.set(1)
        ticks.set(2)
      }(using root)
      check(snapshot(shown).text == "0", "nothing runs before the UI thread is free")
      settle()
      check(snapshot(shown).text == "2" && journal.count(m, "text") == 1, "then it runs in a batch: one write")
      val timers = box(leaf("timers"))
      UiThread.schedule(100.millis)(ticks.set(100))(using timers)
      UiThread.interval(30.millis)(ticks.modify(_ + 1))(using timers)
      advance(99.millis)
      check(snapshot(shown).text == "5", "after 99 ms three ticks of 30 ms: 5")
      advance(1.millis)
      check(snapshot(shown).text == "100", "at 100 ms the timer: 100")
      advance(20.millis)
      check(snapshot(shown).text == "101", "at 120 ms the fourth tick: 101")
      Runtime.unmount(timers)
      m = journal.mark()
      advance(1.second)
      check(journal.since(m).isEmpty && snapshot(shown).text == "101", "unmounted: the interval does not run any more")
    }

    scenario("a failure of an asynchronous callback reaches the root's error handler and nothing else (T6)") { p ?=>
      import p.{*, given}
      val m = journal.mark()
      UiThread.runLater(throw new IllegalStateException("late"))(using root)
      check(attempt(settle()) == null, "settling does not throw")
      Future.successful(1).onComplete(_ => throw new IllegalStateException("continuation"))(using environment.executionContext)
      check(attempt(settle()) == null, "nor for a Future's continuation")
      val errors = journal.since(m).filter(_.startsWith("error at"))
      errors.foreach(e => line(s"  $e"))
      check(errors == Seq("error at UiThread.runLater: late", "error at Future: continuation"), "both reached the error handler")
    }

    // --------------------------------------------------------------------------------------------------- release
    group("Release")

    scenario("after the root is unmounted, no holder it used reaches the tree (B-UI9, M1, M2)") { p ?=>
      import p.{*, given}
      val flag  = Property(true)
      val list  = ListProperty("a", "b")
      val keyed = Property(Seq(1, 2))
      val text  = Property("t")
      val model = Property("m")
      val mode  = Property(1)
      leaf(text)
      when(flag)(leaf(text))
      foreach(list)(v => leaf(v))
      foreach(keyed, (n: Int) => n)(n => leaf(n.map(_.toString)))
      dynamic(mode)(n => leaf(text))
      field(model)
      cells.foreach(_.list(list, 2, CellRenderer.Bound((v: com.anjunar.scalaee.property.ReadOnlyProperty[String]) => leaf(v))))
      UiThread.interval(10.millis)(text.modify(_ + "."))(using root)
      Runtime.unmount(root)
      val m = journal.mark()
      flag.set(false)
      list.add("c")
      keyed.set(Seq(3))
      text.set("u")
      model.set("n")
      mode.set(2)
      advance(1.second)
      check(journal.since(m).isEmpty, "writes to every holder and the passing of time reach nothing")
    }

  /** The slots scenario, where the backend has named places. */
  private def slotScenario(c: Conformance): Unit =
    import c.*
    scenario("slots: a slot is emptied before it is filled; control flow inside; a second child is refused (6.2)") { p ?=>
      import p.{*, given}
      slots match
        case None => line("  the backend has no named places")
        case Some(s) =>
          import s.*
          val on                   = Property(true)
          var f: AbstractComponent = null
          f = frame {
            top(leaf("title"))
            center(whenElse(on)(leaf("on"))(leaf("off")))
          }
          line(s"  tree ${snapshot()}")
          def place(name: String): Option[NativeTree] = snapshot(f).slots.find(_._1 == name).flatMap(_._2)
          val m = journal.mark()
          on.set(false)
          val ops     = journal.since(m)
          val emptied = ops.indexWhere(op => op.startsWith("slot") && op.endsWith(".center = -"))
          check(emptied >= 0 && emptied < ops.indexWhere(_.startsWith("create")), "the center is emptied before its new content is created")
          check(place("center").exists(_.text == "off"), "the center shows 'off'")
          val e = attempt(DslLayer.renderInto(f)(top(leaf("second"))))
          check(e.isInstanceOf[IllegalStateException] && place("top").exists(_.text == "title"), "a filled slot refuses a second child")
          val e2 = attempt(DslLayer.renderInto(root)(frame(center(box(top(leaf("x")))))))
          check(e2.isInstanceOf[DslScopeException], "top inside a box inside a frame is refused (D2)")
          check(snapshot().children.length == 1 && root.children.length == 1, "and rolled back: only the first frame remains")
    }

  def stepName(step: com.anjunar.scalaee.property.ListStep[?]): String =
    com.anjunar.scalaee.ui.testkit.headless.Steps.name(step)
