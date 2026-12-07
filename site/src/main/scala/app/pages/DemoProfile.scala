package app.pages

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.reflection.annotation.reflect
import com.anjunar.scalaee.validation.constraints.{Email, NotBlank}

/** The model of the forms page and of the landing page's form. A typed form reads its fields through Scala EE
  * Reflection, and the site describes annotated classes only (`reflectionScope := Annotated`), so the model is public
  * and `@reflect` (UI4); 1.1.7's was a private class with field-targeted annotations on constructor parameters.
  */
@reflect
final class DemoProfile {
  @NotBlank(message = "Name is required") val name: Property[String] = Property("")
  @NotBlank(message = "Email is required") @Email val email: Property[String] = Property("")
}

object DemoProfile {
  def apply(): DemoProfile = new DemoProfile()
}
