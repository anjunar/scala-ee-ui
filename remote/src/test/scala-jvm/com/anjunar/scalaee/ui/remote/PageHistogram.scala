package com.anjunar.scalaee.ui.remote

import java.lang.management.ManagementFactory
import javax.management.ObjectName

/** Which classes a page is made of: how many and how large, more than without it. */
private object PageHistogram {
  def now(): Map[String, (Long, Long)] = {
    val text = ManagementFactory.getPlatformMBeanServer
      .invoke(new ObjectName("com.sun.management:type=DiagnosticCommand"), "gcClassHistogram", Array[AnyRef](null), Array("[Ljava.lang.String;"))
      .asInstanceOf[String]
    val line = "\\s*\\d+:\\s+(\\d+)\\s+(\\d+)\\s+(\\S+).*".r
    text.linesIterator.collect { case line(count, bytes, name) => name -> (count.toLong, bytes.toLong) }.toVector.groupMapReduce(_._1)(_._2)((a, b) => (a._1 + b._1, a._2 + b._2))
  }

  def difference(before: Map[String, (Long, Long)], pages: Int): String =
    now().toVector.map { case (name, (count, bytes)) =>
      val (was, wasBytes) = before.getOrElse(name, (0L, 0L))
      (name, (count - was).toDouble / pages, (bytes - wasBytes).toDouble / pages)
    }.sortBy(-_._3).take(45).map((name, count, bytes) => f"$count%9.1f $bytes%10.0f $name").mkString("\n")
}
