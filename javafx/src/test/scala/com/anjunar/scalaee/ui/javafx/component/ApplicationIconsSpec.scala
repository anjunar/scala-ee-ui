package com.anjunar.scalaee.ui.javafx.component

import com.anjunar.scalaee.ui.javafx.testsupport.FxTestRuntime
import com.anjunar.scalaee.ui.javafx.testsupport.FxTestRuntime.runOnFxAndWait
import java.nio.file.Files
import javafx.scene.image.Image
import javafx.stage.Stage
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class ApplicationIconsSpec extends AnyFlatSpec with Matchers {

  private def pngUrl(size: Int): String = {
    val image = new java.awt.image.BufferedImage(size, size, java.awt.image.BufferedImage.TYPE_INT_ARGB)
    val file  = Files.createTempFile(s"icon-$size", ".png")
    file.toFile.deleteOnExit()
    javax.imageio.ImageIO.write(image, "png", file.toFile)
    file.toUri.toString
  }

  "applicationIcons" should "give every window shown later the icons, but leave a window's own icons alone" in {
    FxTestRuntime.ensureStarted()
    val urls = Seq(pngUrl(16), pngUrl(32))
    runOnFxAndWait() {
      FxRuntime.applicationIcons(urls)
      val plain = new Stage()
      val own   = new Stage()
      val mine  = new Image(pngUrl(48))
      own.getIcons.add(mine)
      try {
        plain.show()
        own.show()
        plain.getIcons.size shouldBe 2
        plain.getIcons.get(0).getWidth shouldBe 16.0
        own.getIcons.size shouldBe 1
        own.getIcons.get(0) shouldBe mine
      } finally {
        plain.close()
        own.close()
        FxRuntime.applicationIcons(Seq.empty)
      }
      val later = new Stage()
      try {
        later.show()
        later.getIcons shouldBe empty
      } finally later.close()
    }
  }
}
