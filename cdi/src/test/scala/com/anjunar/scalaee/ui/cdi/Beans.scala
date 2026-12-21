package com.anjunar.scalaee.ui.cdi

import com.anjunar.scalaee.annotation.PreDestroy
import com.anjunar.scalaee.cdi.context.{ApplicationScoped, Dependent, RequestScoped}
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.reflection.annotation.reflect
import com.anjunar.scalaee.validation.constraints.NotBlank

import scala.collection.mutable

// The suites' beans: a request-scoped visitor, which a render fills in its first turn, and an application-scoped greeter
// that reaches it through its client proxy, as a page's services reach the request (2.0, 10.3).

object Ledger:
  val destroyed: mutable.ArrayBuffer[String] = mutable.ArrayBuffer.empty

trait Visitor:
  def name: String
  def begin(name: String): Unit

@RequestScoped class VisitorState extends Visitor:
  private var current               = "<not begun>"
  def name: String                  = current
  def begin(name: String): Unit     = current = name
  @PreDestroy def ended(): Unit     = Ledger.destroyed += current

trait Greeting:
  def greet(what: String): String

@ApplicationScoped class Greeter(visitor: Visitor) extends Greeting:
  def greet(what: String): String = s"$what for ${visitor.name}"

/** A form's model: live validation must read its holder's value (D3). */
@reflect final class Profile:
  @NotBlank val name: Property[String] = Property("")

/** A helper that belongs to the component that injects it, as a form's uploads do. */
@Dependent class Uploads:
  @PreDestroy def released(): Unit = Ledger.destroyed += "uploads"
