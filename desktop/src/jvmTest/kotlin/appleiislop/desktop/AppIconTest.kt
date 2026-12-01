// SPDX-FileCopyrightText: 2026 The Beebslop contributors
// SPDX-FileCopyrightText: 2026 The AppleIIslop contributors
// SPDX-License-Identifier: BSD-3-Clause

package appleiislop.desktop

import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals

class AppIconTest {
    @Test
    fun rendersTheRainbowAppleOnARoundedTile() {
        val icon = AppIcon.render(512)
        assertEquals(512, icon.width)
        assertEquals(0, icon.getRGB(2, 2) ushr 24, "rounded corners are transparent")
        assertEquals(AppIcon.BACKGROUND, icon.getRGB(256, 30), "the tile above the apple")
        // The apple is 26 x 28 square pixels, 3/4 of the height, centred.
        val height = 384
        val width = height * 26 / 28
        fun cell(x: Int, y: Int) = icon.getRGB((512 - width) / 2 + (2 * x + 1) * width / 52, (512 - height) / 2 + (2 * y + 1) * height / 56)
        assertEquals(0xFF61BB46.toInt(), cell(20, 0), "green leaf")
        assertEquals(AppIcon.BACKGROUND, cell(24, 15), "the bite shows the tile")
        val stripes = listOf(8 to 0xFF61BB46, 12 to 0xFFFDB827, 15 to 0xFFF5821F, 18 to 0xFFE03A3E, 21 to 0xFF963D97, 25 to 0xFF009DDC)
        for ((row, colour) in stripes) assertEquals(colour.toInt(), cell(10, row), "stripe on row $row")
        File("build/icon").mkdirs()
        ImageIO.write(icon, "png", File("build/icon/appleiislop-512.png"))
    }
}
