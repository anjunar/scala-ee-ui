package app

import com.anjunar.scalaee.property.{Subscriptions, Subscription, ListProperty, Property}

final class Model {
  val name  = Property("")
  val other = Property("")
  private val bag = new Subscriptions()
  name.onChange((_, value) => println(value))
  name.onChange((_, value) => println(value))
  name.onChange((_, next) => value.value.set(next))
  other.onChange { (_, value) =>
    val trimmed = value.trim
    println(trimmed)
  }
  other.onChange((_, value) => println(value))
  own(bag)
  other.bindBidirectional(name)
  private var active = true
  own(Subscription.onClose { active = false })
  name.own(Subscription.onClose {
    active = false
    println("closed")
  })
}

object Events {
  private var listeners = Set.empty[() => Unit]

  def onChanged(listener: () => Unit): Subscription = {
    listeners += listener
    Subscription.onClose { listeners -= listener }
  }

  def onClosed(listener: () => Unit): Subscription = Subscription.onClose { listener() }

  val closing: Subscription = Subscription.onClose {
    listeners = Set.empty
    println("closed")
  }
}

object Lists {
  val shelves  = ListProperty("Backlog", "Reading")
  val typed    = ListProperty[String]()
  val explicit = ListProperty[Int](
      1,
      2
  )
  val remote = RemoteListProperty(
    loader = load,
    initialQuery = query,
    initialItems = items,
    initialOffset = 0
  )
  val remoteOther = RemoteListProperty(load, query, initialItems = seed.toSeq)
}

final class Panel extends AbstractComponent {
  override def dispose(): Unit = {
    println("gone")
    super.dispose()
  }
}
