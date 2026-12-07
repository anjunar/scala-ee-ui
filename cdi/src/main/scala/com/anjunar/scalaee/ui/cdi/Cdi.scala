package com.anjunar.scalaee.ui.cdi

import com.anjunar.scalaee.cdi.inject.{Instance, Singleton}
import com.anjunar.scalaee.property.resolution.PropertyResolver
import com.anjunar.scalaee.reflection.TypeToken
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.context.Context
import com.anjunar.scalaee.ui.forms.FormSupport
import com.anjunar.scalaee.validation.cdi.ValidatorFactoryCustomizer
import com.anjunar.scalaee.validation.property.PropertyValueAccess
import com.anjunar.scalaee.validation.spi.MessageCatalog
import com.anjunar.scalaee.validation.{Validator, ValidatorFactory}

/** The container in the tree (11.2; 2.0, 10.2; UI5, D1). Components are not beans: a component obtains one with
  * `inject[T]`, which finds the container provided on the root or on an ancestor.
  */
object Cdi:

  /** Where a tree's container is provided. */
  val context: Context[Instance[Any]] = Context.create[Instance[Any]]("Cdi")

  /** Provides `container` to `component` and its subtree, and with it the forms' support from its beans (D3). Usually
    * called on a root, before or while it composes.
    */
  def provide(container: Instance[Any])(using component: AbstractComponent): Unit =
    context.provide(container)
    FormSupport.context.provide(formSupport(container))

  /** The container `component`'s tree provides; a `NoSuchElementException` that names the component without one. */
  def container(using component: AbstractComponent): Instance[Any] = context.require

  /** The forms' support from a container's beans (D3): its `Validator`, a `PropertyResolver` bean or a resolver of its
    * own, and every `MessageCatalog` bean, which Validation's factory was given too.
    */
  def formSupport(container: Instance[Any]): FormSupport =
    val validator = container.select[Validator]
    val resolver  = container.select[PropertyResolver]
    val catalogs  = container.select[MessageCatalog]
    new FormSupport(
      if resolver.isResolvable then resolver.get else new PropertyResolver,
      if validator.isResolvable then Some(validator.get) else None,
      if catalogs.isUnsatisfied then Nil else catalogs.iterator.toSeq
    )

/** The bean of type `T` from the container of `component`'s tree (2.0, 10.1). Fails at once, naming the type and the
  * component, where no bean or more than one has that type.
  */
def inject[T](using component: AbstractComponent, token: TypeToken[T]): T =
  val found = Cdi.container.select[T]
  def where = s"for '${component.getClass.getSimpleName}'"
  if found.isUnsatisfied then throw new NoSuchElementException(s"No bean of type ${token.tpe.show} $where.")
  if found.isAmbiguous then throw new IllegalStateException(s"More than one bean of type ${token.tpe.show} $where.")
  found.get

/** Live validation reads Property's logical values (UI4, D3): the factory Validation's CDI module builds reads them
  * through `PropertyValueAccess`, which reads a plain member as it is (D3).
  */
@Singleton class PropertyValues extends ValidatorFactoryCustomizer:
  def customize(builder: ValidatorFactory.Builder): Unit =
    val _ = builder.valueAccess(PropertyValueAccess.default)
