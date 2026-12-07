package b.pages

import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.reflection.annotation.reflect
import com.anjunar.scalaee.validation.Valid
import com.anjunar.scalaee.validation.constraints.*

// U0's model of the form page (u0/family/models), unchanged but for @reflect: holders of Scala EE Property, Validation's
// constraints, nothing of a UI library.

@reflect final class SiteSettings {
  @NotBlank @Size(max = 80) val name: Property[String] = Property("")
  @NotBlank @Email val email: Property[String]         = Property("")
  @Min(1) @Max(65535) val mailPort: Property[Int]      = Property(587)
  @Size(max = 400) val description: Property[String]   = Property("")
  @Valid val address: Property[Address]                = Property(Address())
  @Valid val links: ListProperty[Link]                 = ListProperty()
}

@reflect final class Address {
  @NotBlank val street: Property[String]                      = Property("")
  @NotBlank @Size(min = 5, max = 5) val zip: Property[String] = Property("")
  @NotBlank val city: Property[String]                        = Property("")
}

@reflect final class Link {
  @NotBlank @Size(max = 40) val title: Property[String] = Property("")
  @NotBlank @URL val url: Property[String]              = Property("")
}
