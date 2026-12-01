// SPDX-FileCopyrightText: 2026 The AppleIIslop contributors
// SPDX-License-Identifier: BSD-3-Clause

package appleiislop.desktop

import java.awt.Color
import java.awt.Image
import java.awt.RenderingHints
import java.awt.Taskbar
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.imageio.ImageIO
import javax.swing.JFrame

/**
 * The application icon: the Apple II's six-colour apple, in square pixels on a
 * dark rounded square, shaped and sized like Elkslop's and Beebslop's icons so
 * they sit alike in the Dock. The logo is Apple's trademark (see NOTICE). The
 * native icon encoders are Beebslop's.
 */
object AppIcon {
    private val APPLE = arrayOf(
        "...................ggg....",
        ".................ggggg....",
        "................ggggg.....",
        "...............ggggg......",
        "..............ggggg.......",
        "..............ggg.........",
        "..........................",
        ".....ggggggg....gggggggg..",
        "...gggggggggg..ggggggggggg",
        "..gggggggggggggggggggggggg",
        ".ggggggggggggggggggggggggg",
        ".yyyyyyyyyyyyyyyyyyyyyyyy.",
        "yyyyyyyyyyyyyyyyyyyyyyy...",
        "yyyyyyyyyyyyyyyyyyyyyy....",
        "ooooooooooooooooooooo.....",
        "ooooooooooooooooooooo.....",
        "ooooooooooooooooooooo.....",
        "rrrrrrrrrrrrrrrrrrrrrr....",
        "rrrrrrrrrrrrrrrrrrrrrrr...",
        "rrrrrrrrrrrrrrrrrrrrrrrrr.",
        "pppppppppppppppppppppppppp",
        ".ppppppppppppppppppppppppp",
        ".ppppppppppppppppppppppppp",
        "..bbbbbbbbbbbbbbbbbbbbbbbb",
        "..bbbbbbbbbbbbbbbbbbbbbbbb",
        "...bbbbbbbbbbbbbbbbbbbbbb.",
        "....bbbbbbbbb..bbbbbbbbb..",
        "......bbbbbb....bbbbbb....",
    )

    /** The stripes from the top, as in the logo. */
    private val PALETTE = mapOf(
        'g' to 0xFF61BB46.toInt(), // green, and the leaf
        'y' to 0xFFFDB827.toInt(), // yellow
        'o' to 0xFFF5821F.toInt(), // orange
        'r' to 0xFFE03A3E.toInt(), // red
        'p' to 0xFF963D97.toInt(), // purple
        'b' to 0xFF009DDC.toInt(), // blue
    )

    /** The background: a dark warm grey, muted like the other icons', so the stripes stand out. */
    const val BACKGROUND = 0xFF3A3632.toInt()

    private val apple: BufferedImage by lazy {
        BufferedImage(APPLE[0].length, APPLE.size, BufferedImage.TYPE_INT_ARGB).apply {
            for ((y, row) in APPLE.withIndex()) {
                for ((x, char) in row.withIndex()) PALETTE[char]?.let { setRGB(x, y, it) }
            }
        }
    }

    /** The icon at [size] x [size] pixels. */
    fun render(size: Int): BufferedImage {
        val image = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
        val g = image.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.color = Color(BACKGROUND, true)
        val corner = size * 0.36
        g.fill(RoundRectangle2D.Double(0.0, 0.0, size.toDouble(), size.toDouble(), corner, corner))
        // The apple fills 3/4 of the height, centred, keeping its pixels square.
        val height = size * 3 / 4
        val width = height * APPLE[0].length / APPLE.size
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR)
        g.drawImage(apple, (size - width) / 2, (size - height) / 2, width, height, null)
        g.dispose()
        return image
    }

    /** The icon as PNG bytes at [size] x [size] pixels. */
    fun png(size: Int): ByteArray =
        ByteArrayOutputStream().also { ImageIO.write(render(size), "png", it) }.toByteArray()

    /**
     * Writes the icon for a packaged app: .icns (macOS), .ico (Windows) or .png
     * (Linux), chosen by [file]'s extension. Both containers hold PNG images.
     */
    fun writeFile(file: File) {
        val bytes = when (file.extension.lowercase()) {
            "icns" -> icns()
            "ico" -> ico()
            "png" -> png(512)
            else -> throw IllegalArgumentException("Unknown icon type: ${file.name}")
        }
        file.parentFile?.mkdirs()
        file.writeBytes(bytes)
    }

    /** Apple icon image: a big-endian "icns" header, then typed PNG entries. */
    private fun icns(): ByteArray {
        // ic11-ic14 and ic10 are the Retina (@2x) versions of 16, 32, 128, 256 and 512.
        // Not icp6: iconutil reads it as 48 pixels.
        val types = listOf(
            "icp4" to 16, "icp5" to 32, "ic07" to 128, "ic08" to 256, "ic09" to 512,
            "ic11" to 32, "ic12" to 64, "ic13" to 256, "ic14" to 512, "ic10" to 1024,
        )
        val entries = ByteArrayOutputStream()
        val out = DataOutputStream(entries)
        for ((type, size) in types) {
            val data = png(size)
            out.writeBytes(type)
            out.writeInt(8 + data.size)
            out.write(data)
        }
        val file = ByteArrayOutputStream()
        DataOutputStream(file).apply {
            writeBytes("icns")
            writeInt(8 + entries.size())
            write(entries.toByteArray())
        }
        return file.toByteArray()
    }

    /** Windows icon: a little-endian directory of PNG images (Vista and later). */
    private fun ico(): ByteArray {
        val images = listOf(16, 32, 48, 64, 128, 256).map { it to png(it) }
        val header = ByteBuffer.allocate(6 + 16 * images.size).order(ByteOrder.LITTLE_ENDIAN)
        header.putShort(0).putShort(1).putShort(images.size.toShort())
        var offset = header.capacity()
        for ((size, data) in images) {
            header.put((size % 256).toByte()).put((size % 256).toByte()) // 0 means 256
            header.put(0).put(0).putShort(1).putShort(32)
            header.putInt(data.size).putInt(offset)
            offset += data.size
        }
        return ByteArrayOutputStream().apply {
            write(header.array())
            for ((_, data) in images) write(data)
        }.toByteArray()
    }

    /** Window icons (title bar, Windows taskbar, Linux docks) and the macOS Dock icon. */
    fun install(frame: JFrame) {
        frame.iconImages = listOf(16, 32, 64, 128, 256).map(::render)
        try {
            val taskbar = Taskbar.getTaskbar()
            if (taskbar.isSupported(Taskbar.Feature.ICON_IMAGE)) taskbar.iconImage = render(512) as Image
        } catch (_: UnsupportedOperationException) {
            // No taskbar on this platform; window icons are enough.
        } catch (_: SecurityException) {
        }
    }
}
