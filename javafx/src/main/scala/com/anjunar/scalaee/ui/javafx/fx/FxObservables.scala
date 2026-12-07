package com.anjunar.scalaee.ui.javafx.fx

import com.anjunar.scalaee.property.ReadOnlyProperty
import com.anjunar.scalaee.ui.component.AbstractComponent
import java.lang.{Boolean as JBoolean, Double as JDouble, Integer as JInteger, Long as JLong}
import javafx.beans.{property as jfxp}
import javafx.beans.value.{ObservableBooleanValue, ObservableNumberValue, ObservableValue}
import javafx.collections.{FXCollections, ObservableList}
import javafx.util.Subscription

trait LowPriorityFxSources {

  // A holder of Scala EE Property is a source as well (13.2): a setter takes a value, a holder or an observable.
  given holderBooleanSource: FxBooleanSource[ReadOnlyProperty[Boolean]] with {
    override def current(source: ReadOnlyProperty[Boolean]): Boolean = source.get
    override def observe(source: ReadOnlyProperty[Boolean])(f: Boolean => Unit): Subscription = {
      val subscription = source.observe(v => f(v))
      () => subscription.close()
    }
  }

  given holderDoubleSource: FxDoubleSource[ReadOnlyProperty[Double]] with {
    override def current(source: ReadOnlyProperty[Double]): Double = source.get
    override def observe(source: ReadOnlyProperty[Double])(f: Double => Unit): Subscription = {
      val subscription = source.observe(v => f(v))
      () => subscription.close()
    }
  }

  given holderIntSource: FxIntSource[ReadOnlyProperty[Int]] with {
    override def current(source: ReadOnlyProperty[Int]): Int = source.get
    override def observe(source: ReadOnlyProperty[Int])(f: Int => Unit): Subscription = {
      val subscription = source.observe(v => f(v))
      () => subscription.close()
    }
  }

  given boxedBooleanSource: FxBooleanSource[ObservableValue[JBoolean]] with {
    override def current(source: ObservableValue[JBoolean]): Boolean =
      java.lang.Boolean.TRUE == source.getValue
    override def observe(source: ObservableValue[JBoolean])(f: Boolean => Unit): Subscription =
      source.subscribe(v => f(java.lang.Boolean.TRUE == v))
  }

  given boxedDoubleSource: FxDoubleSource[ObservableValue[JDouble]] with {
    override def current(source: ObservableValue[JDouble]): Double = {
      val v = source.getValue
      if (v == null) 0.0 else v.doubleValue()
    }
    override def observe(source: ObservableValue[JDouble])(f: Double => Unit): Subscription =
      source.subscribe(v => f(if (v == null) 0.0 else v.doubleValue()))
  }

  given boxedIntSource: FxIntSource[ObservableValue[JInteger]] with {
    override def current(source: ObservableValue[JInteger]): Int = {
      val v = source.getValue
      if (v == null) 0 else v.intValue()
    }
    override def observe(source: ObservableValue[JInteger])(f: Int => Unit): Subscription =
      source.subscribe(v => f(if (v == null) 0 else v.intValue()))
  }
}

trait FxBooleanSource[-S] {
  def current(source: S): Boolean
  def observe(source: S)(f: Boolean => Unit): Subscription
}

object FxBooleanSource extends LowPriorityFxSources {
  given nativeBooleanValueSource: FxBooleanSource[ObservableBooleanValue] with {
    override def current(source: ObservableBooleanValue): Boolean = source.get()
    override def observe(source: ObservableBooleanValue)(f: Boolean => Unit): Subscription =
      source.subscribe(v => f(java.lang.Boolean.TRUE == v))
  }

  given scalaBooleanObservableSource: FxBooleanSource[ObservableValue[Boolean]] with {
    override def current(source: ObservableValue[Boolean]): Boolean = source.getValue
    override def observe(source: ObservableValue[Boolean])(f: Boolean => Unit): Subscription =
      source.subscribe(v => f(v))
  }
}

trait FxDoubleSource[-S] {
  def current(source: S): Double
  def observe(source: S)(f: Double => Unit): Subscription
}

object FxDoubleSource extends LowPriorityFxSources {
  given nativeNumberValueSource: FxDoubleSource[ObservableNumberValue] with {
    override def current(source: ObservableNumberValue): Double = source.doubleValue()
    override def observe(source: ObservableNumberValue)(f: Double => Unit): Subscription =
      source.subscribe(v => f(if (v == null) 0.0 else v.doubleValue()))
  }

  given scalaDoubleObservableSource: FxDoubleSource[ObservableValue[Double]] with {
    override def current(source: ObservableValue[Double]): Double = source.getValue
    override def observe(source: ObservableValue[Double])(f: Double => Unit): Subscription =
      source.subscribe(v => f(v))
  }
}

trait FxIntSource[-S] {
  def current(source: S): Int
  def observe(source: S)(f: Int => Unit): Subscription
}

object FxIntSource extends LowPriorityFxSources {
  given nativeIntNumberValueSource: FxIntSource[ObservableNumberValue] with {
    override def current(source: ObservableNumberValue): Int = source.intValue()
    override def observe(source: ObservableNumberValue)(f: Int => Unit): Subscription =
      source.subscribe(v => f(if (v == null) 0 else v.intValue()))
  }

  given scalaIntObservableSource: FxIntSource[ObservableValue[Int]] with {
    override def current(source: ObservableValue[Int]): Int = source.getValue
    override def observe(source: ObservableValue[Int])(f: Int => Unit): Subscription =
      source.subscribe(v => f(v))
  }
}

object FxObservables {

  def prop[T](initial: T): jfxp.SimpleObjectProperty[T] =
    new jfxp.SimpleObjectProperty[T](initial)

  def optionProp[T >: Null](initial: Option[T] = None): jfxp.SimpleObjectProperty[Option[T]] =
    new jfxp.SimpleObjectProperty[Option[T]](initial)

  def stringProp(initial: String = ""): jfxp.SimpleStringProperty =
    new jfxp.SimpleStringProperty(initial)

  def boolProp(initial: Boolean = false): jfxp.SimpleBooleanProperty =
    new jfxp.SimpleBooleanProperty(initial)

  def intProp(initial: Int = 0): jfxp.SimpleIntegerProperty =
    new jfxp.SimpleIntegerProperty(initial)

  def longProp(initial: Long = 0L): jfxp.SimpleLongProperty =
    new jfxp.SimpleLongProperty(initial)

  def doubleProp(initial: Double = 0.0): jfxp.SimpleDoubleProperty =
    new jfxp.SimpleDoubleProperty(initial)

  def observableList[T](items: T*): ObservableList[T] = {
    val list = FXCollections.observableArrayList[T]()
    items.foreach(list.add)
    list
  }

  def observe[T](source: ObservableValue[T])(listener: T => Unit)(using
      owner: AbstractComponent
  ): Subscription = {
    owner.checkAlive("observe")
    owner.ownFx(source.subscribe(v => listener(v)))
  }

  def observeBoolean[S](source: S)(listener: Boolean => Unit)(using
      ev: FxBooleanSource[S],
      owner: AbstractComponent
  ): Subscription = {
    owner.checkAlive("observeBoolean")
    owner.ownFx(ev.observe(source)(listener))
  }

  def observeDouble[S](source: S)(listener: Double => Unit)(using
      ev: FxDoubleSource[S],
      owner: AbstractComponent
  ): Subscription = {
    owner.checkAlive("observeDouble")
    owner.ownFx(ev.observe(source)(listener))
  }

  def observeInt[S](source: S)(listener: Int => Unit)(using
      ev: FxIntSource[S],
      owner: AbstractComponent
  ): Subscription = {
    owner.checkAlive("observeInt")
    owner.ownFx(ev.observe(source)(listener))
  }

  def bindTo[T](target: jfxp.Property[T], source: ObservableValue[? <: T])(using
      owner: AbstractComponent
  ): Subscription = {
    owner.checkAlive("bindTo")
    target.bind(source)
    owner.ownFx(() => target.unbind())
  }

  def bindBidirectional[T](a: jfxp.Property[T], b: jfxp.Property[T])(using
      owner: AbstractComponent
  ): Subscription = {
    owner.checkAlive("bindBidirectional")
    a.bindBidirectional(b)
    owner.ownFx(() => a.unbindBidirectional(b))
  }

  /** Null-safe projection of a nullable JavaFX `ObservableValue[T]` into `ObservableValue[Option[T]]`. */
  extension [T >: Null](source: ObservableValue[T]) {
    def asOptionObservable: ObservableValue[Option[T]] =
      source.map(v => Option(v)).orElse(None)
  }
}
