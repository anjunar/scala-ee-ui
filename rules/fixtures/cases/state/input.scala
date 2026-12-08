package app

import ui.core.state.{CompositeDisposable, Disposable, ListProperty, Property}

final class Model {
  val name  = Property("")
  val other = Property("")
  private val bag = new CompositeDisposable()
  name.observeWithoutInitial(value => println(value))
  name.observeWithoutInitial(println)
  name.observeWithoutInitial(value.value.set)
  other.observeWithoutInitial { value =>
    val trimmed = value.trim
    println(trimmed)
  }
  other.observeWithoutInitial((value: String) => println(value))
  addDisposable(bag)
  subscribeBidirectional(name, other)
  private var active = true
  addDisposable(() => active = false)
  name.addDisposable(() => {
    active = false
    println("closed")
  })
}

object Events {
  private var listeners = Set.empty[() => Unit]

  def onChanged(listener: () => Unit): Disposable = {
    listeners += listener
    () => listeners -= listener
  }

  def onClosed(listener: () => Unit): Disposable = () => listener()

  val closing: Disposable = () => {
    listeners = Set.empty
    println("closed")
  }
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
