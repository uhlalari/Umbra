package dev.uhlalari.umbra.presentation.game

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import dev.uhlalari.umbra.R
import dev.uhlalari.umbra.domain.ArtifactKind

@get:DrawableRes
val ArtifactKind.drawableRes: Int
    get() = when (this) {
        ArtifactKind.HAT -> R.drawable.item_hat
        ArtifactKind.LANTERN -> R.drawable.item_lantern
        ArtifactKind.MUSHROOM -> R.drawable.item_mushroom
        ArtifactKind.SCROLL -> R.drawable.item_scroll
        ArtifactKind.KEY -> R.drawable.item_key
        ArtifactKind.GNOME_WISE -> R.drawable.gnome_wise
        ArtifactKind.GNOME_CYBER -> R.drawable.gnome_cyber
    }

@get:StringRes
val ArtifactKind.labelRes: Int
    get() = when (this) {
        ArtifactKind.HAT -> R.string.artifact_hat
        ArtifactKind.LANTERN -> R.string.artifact_lantern
        ArtifactKind.MUSHROOM -> R.string.artifact_mushroom
        ArtifactKind.SCROLL -> R.string.artifact_scroll
        ArtifactKind.KEY -> R.string.artifact_key
        ArtifactKind.GNOME_WISE -> R.string.artifact_gnome_wise
        ArtifactKind.GNOME_CYBER -> R.string.artifact_gnome_cyber
    }

