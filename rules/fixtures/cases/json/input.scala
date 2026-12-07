package app.json

import scala.annotation.meta.field
import scala.scalajs.js
import ui.core.state.Property
import ui.json.{JsonId, JsonIgnore, JsonMapper, JsonProperty, JsonSchema, JsonSubType, JsonSubTypes, JsonType}

// scalajs-ui-json's models, schemas and calls; the family's mapper binds the classes Reflection describes.
final class BlogComment(
  @(JsonId @field)()
  var id: String = "",
  var text: String = "",
  @(JsonProperty @field)("$links")
  var links: Seq[String] = Nil,
  @(JsonIgnore @field)(deserializable = true)
  var authorName: String = "",
  @(JsonIgnore @field)(serializable = true)
  var password: String = "",
  @(JsonIgnore @field)()
  var cache: String = ""
)

class Thumbnail {
  @(JsonId @field)()
  val id: Property[String] = Property("")
}

final class Page(var rows: Seq[BlogComment] = Nil, var size: Int = 0)

final class State(var modules: Seq[State.Module] = Nil)

object State {
  given JsonSchema[State] = JsonSchema.derived[State]

  @JsonSubTypes(new JsonSubType(classOf[KnownModule]))
  class Module

  @JsonType("known")
  final class KnownModule extends Module
}

final class Table[M](var rows: Seq[M] = Nil)

object Table {
  inline given schema[M](using row: JsonSchema[M]): JsonSchema[Table[M]] = JsonSchema[Table[M]](() => new Table[M]())
}

object Calls {
  def read[M](value: js.Dynamic)(using JsonSchema[M]): M = JsonMapper.deserialize[M](value)

  def page(source: String): Page = JsonMapper.deserialize[Page](js.JSON.parse(source))

  def all(values: Seq[js.Dynamic]): Seq[Page] = values.map(JsonMapper.deserialize[Page](_))

  def send(comment: BlogComment): js.Dynamic = JsonMapper.serialize(comment)

  def list(values: js.Array[js.Dynamic], schema: JsonSchema[Page]): Seq[Page] =
    JsonMapper(schema).deserializeArray(values, schema)
}
