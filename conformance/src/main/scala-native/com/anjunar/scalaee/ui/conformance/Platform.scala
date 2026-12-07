package com.anjunar.scalaee.ui.conformance

object Platform:
  def args(received: Array[String]): Seq[String] = received.toSeq
  def allocatedBytes(): Long                     = -1L
  def usedHeapAfterGc(): Long                    = -1L
