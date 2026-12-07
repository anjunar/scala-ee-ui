//> using scala 3.9.0
//> using dep org.scala-lang::scala3-compiler:3.9.0

/** Reads TASTy files the way the TASTy inspector does (`-from-tasty`), with extra compiler options, to see whether an
  * option such as `-scalajs` changes what can be read.
  */
object FromTasty {
  def main(args: Array[String]): Unit = {
    val classpath = args(0)
    val extra     = args(1).split(' ').filter(_.nonEmpty).toList
    args.drop(2).foreach { file =>
      val options  = List("-from-tasty", "-Yretain-trees", "-Ystop-after:readTasty", "-classpath", classpath) ++ extra :+ file
      val reporter = dotty.tools.dotc.Main.process(options.toArray)
      println(s"${java.nio.file.Paths.get(file).getFileName} ${extra.mkString(" ")}: ${reporter.errorCount} errors")
    }
  }
}
