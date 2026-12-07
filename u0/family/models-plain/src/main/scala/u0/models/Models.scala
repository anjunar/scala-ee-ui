package u0.models

import com.anjunar.scalaee.property.{ListProperty, Property}

// The model of U0's form page without Validation's constraints: what the form costs without them (B-U1b, decomposed).

final class SiteSettings:
  val name: Property[String]        = Property("")
  val email: Property[String]       = Property("")
  val mailPort: Property[Int]       = Property(587)
  val description: Property[String] = Property("")
  val address: Property[Address]    = Property(Address())
  val links: ListProperty[Link]     = ListProperty()

final class Address:
  val street: Property[String] = Property("")
  val zip: Property[String]    = Property("")
  val city: Property[String]   = Property("")

final class Link:
  val title: Property[String] = Property("")
  val url: Property[String]   = Property("")
