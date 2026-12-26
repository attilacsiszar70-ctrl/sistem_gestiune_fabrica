package com.example.sistem_gestiune_fabrica.screens

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Pistol de pulverizat vopsea (nu există în Material Icons), desenat pe grila standard 24x24. */
val PictogramaPistolVopsit: ImageVector by lazy {
    ImageVector.Builder(
        name = "PistolVopsit",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        listOf(
            "M10,1.5h7.5l-1.2,5.5h-5.1z", // cana de vopsea
            "M7.5,8H19a2.5,2.5 0,0 1,2.5 2.5V12.5H7.5z", // corpul
            "M5,9h1.7v2.5H5z", // duza
            "M15.5,13.3h5l1.3,9.2h-4.8z", // mânerul
            "M11.3,13.3h1.6c0,1.8 0.5,3 1.7,4l-1,1.2c-1.6,-1.2 -2.3,-3 -2.3,-5.2z", // trăgaciul
            "M2.2,5.4a1,1 0,1 0,2 0a1,1 0,1 0,-2 0z", // jetul
            "M1.2,10.2a1,1 0,1 0,2 0a1,1 0,1 0,-2 0z",
            "M2.2,15a1,1 0,1 0,2 0a1,1 0,1 0,-2 0z"
        ).forEach { addPath(pathData = addPathNodes(it), fill = SolidColor(Color.Black)) }
    }.build()
}
