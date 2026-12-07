package app

import com.anjunar.scalaee.property.{Subscriptions, Property}

final class Model {
  val name  = Property("")
  val other = Property("")
  private val bag = new Subscriptions()
  name.onChange((_, value) => println(value))
  name.onChange((_, value) => println(value))
  own(bag)
  other.bindBidirectional(name)
}
