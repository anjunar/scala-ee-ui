import java.io.{DataInputStream, File, FileInputStream, InputStream}
import java.util.zip.ZipFile

import sbt.*
import sbt.util.Logger

import scala.collection.mutable
import scala.jdk.CollectionConverters.*

/** The scans of docs/ARCHITECTURE.md 5.3 and 18.4 for the neutral modules: every class a module's class files refer to,
  * read from their constant pools (class entries and the descriptors and signatures that name types), must be of the
  * module itself, of Scala EE Property, of Scala's library, or of the parts of the JDK that Scala.js and Scala Native
  * also provide (java.lang, java.util, java.math; java.math because scala.math.BigDecimal, which the plural rules of
  * i18n use, is built on it). That no JVM-only API is used where all three platforms share code is shown by linking the
  * same code for Scala.js and Scala Native; this scan shows that no toolkit type and no other library is.
  */
object Scans {

  private val allowed = Seq(
    "com/anjunar/scalaee/ui/",
    "com/anjunar/scalaee/property/",
    "scala/",
    "java/lang/",
    "java/util/",
    "java/math/",
    "java/io/Serializable"
  )
  // B-UI10: no type of Remote exists in a local module.
  private val remote  = "com/anjunar/scalaee/ui/remote/"
  private val refused = Seq("scala/scalajs/", "scala/scalanative/", "java/lang/reflect/", remote)

  /** `besides` are the other packages a module may use. */
  def neutral(module: String, classes: File, log: Logger, besides: Seq[String] = Nil): Seq[String] = {
    val files      = (classes ** "*.class").get()
    val referenced = mutable.TreeMap.empty[String, mutable.TreeSet[String]]
    files.foreach { file =>
      val owner = classes.toPath.relativize(file.toPath).toString.replace('\\', '/').stripSuffix(".class")
      referencedTypes(file).foreach(t => referenced.getOrElseUpdate(t, mutable.TreeSet.empty) += owner)
    }
    val outside = referenced.filter { case (t, _) => refused.exists(t.startsWith) || !(allowed ++ besides).exists(t.startsWith) }
    val jdk     = referenced.keys.filter(t => t.startsWith("java/")).toSeq
    log.info(s"$module: ${files.size} class files, ${referenced.size} referenced types, ${jdk.size} of them from the JDK")
    jdk.foreach(t => log.info(s"  $module uses $t"))
    outside.toSeq.map { case (t, owners) => s"$module refers to $t (from ${owners.take(3).mkString(", ")})" }
  }

  /** 5.3: a view model names no type of Scala EE UI. `own` is the module's own package, which lies below Scala EE UI's. */
  def viewModel(module: String, classes: File, own: String, log: Logger): Seq[String] = {
    val files = (classes ** "*.class").get()
    val ui = files.flatMap { file =>
      val owner = classes.toPath.relativize(file.toPath).toString.replace('\\', '/').stripSuffix(".class")
      referencedTypes(file).filter(t => t.startsWith("com/anjunar/scalaee/ui/") && !t.startsWith(own)).map(t => s"$module refers to $t (from $owner)")
    }
    log.info(s"$module: ${files.size} class files, ${ui.size} references to Scala EE UI")
    ui.distinct
  }

  /** B-UI10 and 12.5, for the JAR of a module that a server runs. It refers to no type of Remote, so an application that
    * does not depend on Remote contains none of it. And none of its objects holds a reactive value: an object is one for
    * all trees, on a server the trees of many threads, and a holder belongs to one tree's turns.
    */
  def server(module: String, jar: File, log: Logger): Seq[String] = {
    val zip = new ZipFile(jar)
    try {
      val files = zip.entries.asScala.filter(_.getName.endsWith(".class")).map { entry =>
        entry.getName.stripSuffix(".class") -> new ClassFile(zip.getInputStream(entry), entry.getName)
      }.toSeq
      log.info(s"$module: ${files.size} class files, none of them may know Remote, no object may hold a reactive value")
      files.flatMap { case (owner, file) =>
        val known = file.types.filter(_.startsWith(remote)).map(t => s"$module refers to $t (from $owner)")
        val held  =
          if (!file.fields.exists(_._1 == "MODULE$")) Nil
          else file.fields.collect { case (name, descriptor) if holders.exists(descriptor.startsWith) =>
            s"$module shares the reactive value '$name' of the object $owner between all trees (12.5)"
          }
        known.toSeq ++ held
      }
    } finally zip.close()
  }
  private val holders = Seq("Property", "ListProperty", "SetProperty", "MapProperty", "ReadOnly", "Observable")
    .map("Lcom/anjunar/scalaee/property/" + _)

  def dependencies(module: String, jars: Seq[String], expected: Seq[String], log: Logger): Seq[String] = {
    log.info(s"$module depends on: ${jars.mkString(", ")}")
    jars.filterNot(j => expected.exists(e => j.startsWith(e))).map(j => s"$module depends on $j, which 5.3 does not allow")
  }

  private def referencedTypes(file: File): Set[String] = new ClassFile(new FileInputStream(file), file.toString).types

  /** What a class file says of itself: the internal names of the types it refers to, and its fields with their types. */
  private final class ClassFile(stream: InputStream, file: String) {
    private val utf8    = mutable.ArrayBuffer.empty[String]
    private val classes = mutable.ArrayBuffer.empty[Int]
    private val typed   = mutable.ArrayBuffer.empty[Int] // descriptors of NameAndType and MethodType entries

    val fields: Seq[(String, String)] = {
      val in = new DataInputStream(new java.io.BufferedInputStream(stream))
      try {
        require(in.readInt() == 0xcafebabe, s"$file is no class file")
        in.readUnsignedShort()
        in.readUnsignedShort()
        constants(in)
        in.skipNBytes(6)
        in.skipNBytes(2L * in.readUnsignedShort())
        Seq.fill(in.readUnsignedShort()) {
          in.readUnsignedShort()
          val field = utf8(in.readUnsignedShort()) -> utf8(in.readUnsignedShort())
          for (_ <- 1 to in.readUnsignedShort()) {
            in.readUnsignedShort()
            in.skipNBytes(in.readInt().toLong)
          }
          field
        }
      } finally in.close()
    }

    private def constants(in: DataInputStream): Unit = {
      val count = in.readUnsignedShort()
      utf8 ++= Seq.fill(count)(null)
      var i       = 1
      while (i < count) {
        in.readUnsignedByte() match {
          case 1 => utf8(i) = in.readUTF()
          case 7 => classes += in.readUnsignedShort()
          case 8 | 16 | 19 | 20 => in.readUnsignedShort()
          case 3 | 4 => in.readInt()
          case 5 | 6 =>
            in.readLong()
            i += 1
          case 9 | 10 | 11 | 18 | 17 => in.readInt()
          case 12 =>
            in.readUnsignedShort()
            typed += in.readUnsignedShort()
          case 15 =>
            in.readUnsignedByte()
            in.readUnsignedShort()
          case tag => sys.error(s"$file: unknown constant pool tag $tag")
        }
        i += 1
      }
    }

    def types: Set[String] = {
      val names = mutable.Set.empty[String]
      classes.foreach { idx =>
        val name = utf8(idx)
        if (name.startsWith("[")) names ++= inDescriptor(name) else names += name
      }
      typed.foreach(idx => names ++= inDescriptor(utf8(idx)))
      // Field and method descriptors and generic signatures are UTF-8 entries too; every `L…;` in any of them names a type.
      utf8.iterator.filter(s => s != null && s.contains(";") && (s.startsWith("(") || s.startsWith("L") || s.startsWith("[") || s.startsWith("<")))
        .foreach(s => names ++= inDescriptor(s))
      names.toSet
    }
  }

  private val typeInDescriptor = "L([A-Za-z_$0-9/]+)[;<]".r

  private def inDescriptor(descriptor: String): Iterator[String] =
    typeInDescriptor.findAllMatchIn(descriptor).map(_.group(1))
}
