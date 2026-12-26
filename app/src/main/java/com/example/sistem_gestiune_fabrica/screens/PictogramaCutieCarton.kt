package com.example.sistem_gestiune_fabrica.screens

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Cutie de carton închisă, cu bandă adezivă, desenată pe grila standard 24x24. */
val PictogramaCutieCarton: ImageVector by lazy {
    ImageVector.Builder(
        name = "CutieCarton",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        listOf(
            "M12,2L21,6.5L17.4,8.3L8.4,3.8z", // capacul, de o parte și de alta a benzii
            "M6.6,4.7L15.6,9.2L12,11L3,6.5z",
            "M2.5,8L11.3,12.4V22L2.5,17.6z", // fața stângă
            "M12.7,12.4L15.6,10.95V14.4L17.4,13.5V10.05L21.5,8V17.6L12.7,22z" // fața dreaptă, cu capătul benzii
        ).forEach { addPath(pathData = addPathNodes(it), fill = SolidColor(Color.Black)) }
    }.build()
}
