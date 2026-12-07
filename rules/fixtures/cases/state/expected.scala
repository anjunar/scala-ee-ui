package app

import com.anjunar.scalaee.property.{Subscriptions, ListProperty, Property}

final class Model {
  val name  = Property("")
  val other = Property("")
  private val bag = new Subscriptions()
  name.onChange((_, value) => println(value))
  name.onChange((_, value) => println(value))
  own(bag)
  other.bindBidirectional(name)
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
