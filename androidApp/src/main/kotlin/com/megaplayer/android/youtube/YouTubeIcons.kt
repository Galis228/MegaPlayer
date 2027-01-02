package com.megaplayer.android.youtube

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Icons of the YouTube section that the shared set does not have. */
internal object YouTubeIcons {
    val ThumbUp by icon(
        "M1,21h4L5,9L1,9v12z M23,10c0,-1.1 -0.9,-2 -2,-2h-6.31l0.95,-4.57 0.03,-0.32c0,-0.41 -0.17,-0.79 " +
            "-0.44,-1.06L14.17,1 7.59,7.59C7.22,7.95 7,8.45 7,9v10c0,1.1 0.9,2 2,2h9c0.83,0 1.54,-0.5 " +
            "1.84,-1.22l3.02,-7.05c0.09,-0.23 0.14,-0.47 0.14,-0.73v-2z",
    )
    val ThumbUpOutlined by icon(
        "M9,21h9c0.83,0 1.54,-0.5 1.84,-1.22l3.02,-7.05c0.09,-0.23 0.14,-0.47 0.14,-0.73v-2c0,-1.1 -0.9,-2 -2,-2h-6.31l0.95,-4.57 " +
            "0.03,-0.32c0,-0.41 -0.17,-0.79 -0.44,-1.06L14.17,1 7.58,7.59C7.22,7.95 7,8.45 7,9v10c0,1.1 0.9,2 2,2z " +
            "M9,9l4.34,-4.34L12,10h9v2l-3,7H9V9z M1,9h4v12H1z",
        evenOdd = true,
    )
    val Bookmark by icon(
        "M17,3H7c-1.1,0 -1.99,0.9 -1.99,2L5,21l7,-3 7,3V5c0,-1.1 -0.9,-2 -2,-2z M17,18l-5,-2.18L7,18V5h10v13z",
        evenOdd = true,
    )
    val Comment by icon(
        "M20,2H4C2.9,2 2,2.9 2,4v18l4,-4h14c1.1,0 2,-0.9 2,-2V4C22,2.9 21.1,2 20,2z M20,16H5.17L4,17.17V4h16V16z",
        evenOdd = true,
    )
    val Send by icon("M2.01,21L23,12 2.01,3 2,10l15,2 -15,2z")
    val Subscriptions by icon(
        "M4,6h16v2H4z M6,2h12v2H6z M20,10H4c-1.1,0 -2,0.9 -2,2v8c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2v-8C22,10.9 21.1,10 20,10z " +
            "M20,20H4v-8h16V20z M10,12.73v6.53L16,16z",
        evenOdd = true,
    )
    val SubscriptionsFilled by icon(
        "M20,8H4V6h16v2z M18,2H6v2h12V2z M22,12v8c0,1.1 -0.9,2 -2,2H4c-1.1,0 -2,-0.9 -2,-2v-8c0,-1.1 0.9,-2 2,-2h16c1.1,0 2,0.9 2,2z " +
            "M16,16l-6,-3.27v6.53L16,16z",
        evenOdd = true,
    )
    val BellActive by icon(
        "M7.58,4.08L6.15,2.65C3.75,4.48 2.17,7.3 2.03,10.5h2c0.15,-2.65 1.51,-4.97 3.55,-6.42z M19.97,10.5h2c-0.15,-3.2 " +
            "-1.73,-6.02 -4.12,-7.85l-1.42,1.43c2.02,1.45 3.39,3.77 3.54,6.42z M18,11c0,-3.07 -1.64,-5.64 -4.5,-6.32V4c0,-0.83 " +
            "-0.67,-1.5 -1.5,-1.5s-1.5,0.67 -1.5,1.5v0.68C7.63,5.36 6,7.92 6,11v5l-2,2v1h16v-1l-2,-2v-5z " +
            "M12,22c1.1,0 2,-0.9 2,-2h-4c0,1.1 0.9,2 2,2z",
    )
    val BellOff by icon(
        "M20,18.69L7.84,6.14 5.27,3.49 4,4.76l2.8,2.8v0.01c-0.52,0.99 -0.8,2.16 -0.8,3.42v5l-2,2v1h13.73l2,2L21,19.72l-1,-1.03z " +
            "M12,22c1.11,0 2,-0.89 2,-2h-4c0,1.11 0.89,2 2,2z M18,14.68V11c0,-3.08 -1.64,-5.64 -4.5,-6.32V4c0,-0.83 -0.67,-1.5 " +
            "-1.5,-1.5s-1.5,0.67 -1.5,1.5v0.68c-0.51,0.12 -0.99,0.32 -1.45,0.55L18,14.68z",
    )

    private fun icon(
        path: String,
        evenOdd: Boolean = false,
    ) = lazy {
        ImageVector
            .Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(
                pathData = PathParser().parsePathString(path).toNodes(),
                pathFillType = if (evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
                fill = SolidColor(Color.Black),
            ).build()
    }
}
