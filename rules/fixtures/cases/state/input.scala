package app

import ui.core.state.{CompositeDisposable, ListProperty, Property}

final class Model {
  val name  = Property("")
  val other = Property("")
  private val bag = new CompositeDisposable()
  name.observeWithoutInitial(value => println(value))
  name.observeWithoutInitial(println)
  addDisposable(bag)
  subscribeBidirectional(name, other)
}

object Lists {
  val shelves  = ListProperty(js.Array("Backlog", "Reading"))
  val typed    = ListProperty(js.Array[String]())
  val explicit = ListProperty[Int](
    js.Array(
      1,
      2
    )
  )
  val remote = RemoteListProperty(
    loader = load,
    initialQuery = query,
    underlying = js.Array(items*),
    initialOffset = 0
  )
  val remoteOther = RemoteListProperty(load, query, underlying = seed)
}

final class Panel extends AbstractComponent {
  override def dispose(): Unit = {
    println("gone")
    super.dispose()
  }
}
