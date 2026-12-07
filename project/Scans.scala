import java.io.{DataInputStream, File, FileInputStream}

import sbt.*
import sbt.util.Logger

import scala.collection.mutable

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
  private val refused = Seq("scala/scalajs/", "scala/scalanative/", "java/lang/reflect/", "com/anjunar/scalaee/ui/remote/")

  def neutral(module: String, classes: File, log: Logger): Seq[String] = {
    val files      = (classes ** "*.class").get()
    val referenced = mutable.TreeMap.empty[String, mutable.TreeSet[String]]
    files.foreach { file =>
      val owner = classes.toPath.relativize(file.toPath).toString.replace('\\', '/').stripSuffix(".class")
      referencedTypes(file).foreach(t => referenced.getOrElseUpdate(t, mutable.TreeSet.empty) += owner)
    }
    val outside = referenced.filter { case (t, _) => refused.exists(t.startsWith) || !allowed.exists(t.startsWith) }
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

  def dependencies(module: String, jars: Seq[String], expected: Seq[String], log: Logger): Seq[String] = {
    log.info(s"$module depends on: ${jars.mkString(", ")}")
    jars.filterNot(j => expected.exists(e => j.startsWith(e))).map(j => s"$module depends on $j, which 5.3 does not allow")
  }

  /** The internal names of the types a class file refers to. */
  private def referencedTypes(file: File): Set[String] = {
    val in = new DataInputStream(new FileInputStream(file))
    try {
      require(in.readInt() == 0xcafebabe, s"$file is no class file")
      in.readUnsignedShort()
      in.readUnsignedShort()
      val count   = in.readUnsignedShort()
      val utf8    = new Array[String](count)
      val classes = mutable.ArrayBuffer.empty[Int]
      val types   = mutable.ArrayBuffer.empty[Int] // descriptors of NameAndType and MethodType entries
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
            types += in.readUnsignedShort()
          case 15 =>
            in.readUnsignedByte()
            in.readUnsignedShort()
          case tag => sys.error(s"$file: unknown constant pool tag $tag")
        }
        i += 1
      }
      val names = mutable.Set.empty[String]
      classes.foreach { idx =>
        val name = utf8(idx)
        if (name.startsWith("[")) names ++= inDescriptor(name) else names += name
      }
      types.foreach(idx => names ++= inDescriptor(utf8(idx)))
      // Field and method descriptors and generic signatures are UTF-8 entries too; every `L…;` in any of them names a type.
      utf8.iterator.filter(s => s != null && s.contains(";") && (s.startsWith("(") || s.startsWith("L") || s.startsWith("[") || s.startsWith("<")))
        .foreach(s => names ++= inDescriptor(s))
      names.toSet
    } finally in.close()
  }

  private val typeInDescriptor = "L([A-Za-z_$0-9/]+)[;<]".r

  private def inDescriptor(descriptor: String): Iterator[String] =
    typeInDescriptor.findAllMatchIn(descriptor).map(_.group(1))
}
