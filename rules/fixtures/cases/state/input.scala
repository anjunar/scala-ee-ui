package app

import ui.core.state.{CompositeDisposable, Property}

final class Model {
  val name  = Property("")
  val other = Property("")
  private val bag = new CompositeDisposable()
  name.observeWithoutInitial(value => println(value))
  name.observeWithoutInitial(println)
  addDisposable(bag)
  subscribeBidirectional(name, other)
}
