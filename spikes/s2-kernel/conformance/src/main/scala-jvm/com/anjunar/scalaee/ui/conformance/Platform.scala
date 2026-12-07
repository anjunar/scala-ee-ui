package com.anjunar.scalaee.ui.conformance

import java.lang.management.ManagementFactory

object Platform:
  def args(received: Array[String]): Seq[String] = received.toSeq

  private val threads = ManagementFactory.getThreadMXBean.asInstanceOf[com.sun.management.ThreadMXBean]

  /** Bytes this thread allocated so far; -1 where the platform cannot tell. */
  def allocatedBytes(): Long = threads.getCurrentThreadAllocatedBytes

  /** The used heap after collecting; a rough measure of what a tree retains. -1 where the platform cannot tell. */
  def usedHeapAfterGc(): Long =
    val memory = ManagementFactory.getMemoryMXBean
    var i      = 0
    while i < 5 do
      System.gc()
      i += 1
    memory.getHeapMemoryUsage.getUsed
