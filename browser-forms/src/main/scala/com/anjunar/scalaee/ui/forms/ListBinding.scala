package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.{ListChange, ListProperty, ListStep, Property, Subscription}

/** 1.x's `ListProperty.subscribeBidirectional`, which Property has no counterpart for: two lists that follow each other,
  * the receiver adopting the argument's elements first, as `Property.bindBidirectional` does (Prop. 2.2, Q-P12).
  *
  * Each side applies the other's steps and skips its own listener's echo of them (`skipPending`, Prop. 10.4), so a row of
  * an [[ArrayForm]] keeps its control when an element is inserted elsewhere. A change that does not fit the list it is
  * applied to, after writes to both sides in one batch, falls back to taking the other side's elements as a whole.
  */
private[forms] object ListBinding:

  def bindBidirectional[T](receiver: ListProperty[T], other: ListProperty[T]): Subscription =
    receiver.setAll(other.snapshot)
    var fromOther: Subscription    = Subscription.empty
    var fromReceiver: Subscription = Subscription.empty
    fromOther = other.onChange(change => follow(receiver, other, change, fromReceiver))
    fromReceiver = receiver.onChange(change => follow(other, receiver, change, fromOther))
    Subscription.onClose {
      fromOther.close()
      fromReceiver.close()
    }

  private def follow[T](target: ListProperty[T], source: ListProperty[T], change: ListChange[T], echo: Subscription): Unit =
    Property.batch {
      if !applies(target, change) || target.snapshot != source.snapshot then target.setAll(source.snapshot)
      echo.skipPending()
    }

  /** Applies the steps when each one fits the list as the steps before it left it. */
  private def applies[T](target: ListProperty[T], change: ListChange[T]): Boolean =
    change.steps.forall {
      case ListStep.Inserted(index, elements) if index <= target.size =>
        target.insertAll(index, elements)
        true
      case ListStep.Removed(index, elements) if index + elements.length <= target.size =>
        target.removeRange(index, index + elements.length)
        true
      case ListStep.Replaced(index, _, elements) if index + elements.length <= target.size =>
        var k = 0
        while k < elements.length do
          target.update(index + k, elements(k))
          k += 1
        true
      case ListStep.Moved(from, to) if from < target.size && to < target.size =>
        target.move(from, to)
        true
      case ListStep.Permuted(from, permutation) if from + permutation.length <= target.size =>
        val segment = target.snapshot.slice(from, from + permutation.length).toArray[Any]
        val placed  = new Array[Any](permutation.length)
        var i       = 0
        while i < permutation.length do
          placed(permutation(i)) = segment(i)
          i += 1
        var k = 0
        while k < placed.length do
          target.update(from + k, placed(k).asInstanceOf[T])
          k += 1
        true
      case _ => false
    }
