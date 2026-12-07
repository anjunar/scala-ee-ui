package com.anjunar.scalaee.ui.testkit.headless

import com.anjunar.scalaee.property.{Property, ReadOnlyListProperty, ReadOnlyProperty}
import com.anjunar.scalaee.ui.component.{AbstractComponent, CellRenderer, SlotComponent}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.text.TextValue

// The headless backend's DSL, in the shape of every DSL of Scala EE UI (8.1): a factory per component with a block of
// the component's exact type (D1 to D3), a leading text (D2), a capability member (8.2), a block per named place (D7).

def box(body: Box ?=> Unit)(using AbstractComponent): Box = DslLayer.child(new Box)(body)

def pinBox(body: PinBox ?=> Unit)(using AbstractComponent): PinBox = DslLayer.child(new PinBox)(body)

def leaf[T](text: T)(using tv: TextValue[T], parent: AbstractComponent): Leaf =
  DslLayer.child(new Leaf) {
    val self = summon[Leaf]
    TextValue.applyTo(text)(self.setText)(using tv, self)
  }

def button[T](text: T)(body: Button ?=> Unit)(using tv: TextValue[T], parent: AbstractComponent): Button =
  DslLayer.child(new Button) {
    val self = summon[Button]
    TextValue.applyTo(text)(self.setText)(using tv, self)
    body
  }

/** `onActivate { … }` inside a button's block (D6). */
def onActivate(action: => Unit)(using button: Button, scope: AbstractComponent): Unit =
  DslLayer.innermost(button, scope, "onActivate").onActivate(action)

/** `enabled = holder` inside a button's block: a bound boolean property (9.1); a plain value is one write. */
def enabled(value: ReadOnlyProperty[Boolean])(using button: Button, scope: AbstractComponent): Unit =
  val target = DslLayer.innermost(button, scope, "enabled")
  target.own(value.observe(target.setEnabled))

def field(body: Field ?=> Unit)(using AbstractComponent): Field = DslLayer.child(new Field)(body)

/** `bindValue(holder)` inside a control's block: both ways, the control adopts the holder's value first (9.2). */
def bindValue(source: Property[String])(using control: Field, scope: AbstractComponent): Unit =
  DslLayer.innermost(control, scope, "bindValue").bindValue(source)

def frame(body: Frame ?=> Unit)(using AbstractComponent): Frame = DslLayer.child(new Frame)(body)

def top(body: AbstractComponent ?=> Unit)(using frame: Frame, scope: AbstractComponent): SlotComponent =
  DslLayer.innermostSlotOwner(frame, scope, "top")
  DslLayer.child(frame.slot("top"))(body)

def center(body: AbstractComponent ?=> Unit)(using frame: Frame, scope: AbstractComponent): SlotComponent =
  DslLayer.innermostSlotOwner(frame, scope, "center")
  DslLayer.child(frame.slot("center"))(body)

/** A capability member: compiles only where the innermost component has spacing (8.2, D3). */
def spacing[C <: AbstractComponent](value: Int)(using scope: C)(using ev: C <:< HasSpacing): Unit =
  ev(DslLayer.innermost(scope, scope, "spacing")).setSpacing(value)

def list[V](items: ReadOnlyListProperty[V], visible: Int)(body: HList[V] ?=> Unit)(using AbstractComponent): HList[V] =
  DslLayer.child(new HList[V](items, visible))(body)

/** Declarative cells (6.8): the content is built anew for each item a cell shows. */
def cell[V](render: V => AbstractComponent ?=> Unit)(using list: HList[V], scope: AbstractComponent): Unit =
  DslLayer.innermost(list, scope, "cell").install(CellRenderer.Declarative(render))

/** Bound cells (6.8): the content is built once per cell; another item is one write to its holder. */
def cellBound[V](render: ReadOnlyProperty[V] => AbstractComponent ?=> Unit)(using list: HList[V], scope: AbstractComponent): Unit =
  DslLayer.innermost(list, scope, "cellBound").install(CellRenderer.Bound(render))

def boundary(body: AbstractComponent ?=> Unit)(using AbstractComponent): Boundary = DslLayer.child(new Boundary(body)) {}
