package dev.uhlalari.umbra.presentation.game

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import dev.uhlalari.umbra.R
import dev.uhlalari.umbra.domain.ArtifactKind
import dev.uhlalari.umbra.domain.GnomeKind

@get:DrawableRes
val ArtifactKind.drawableRes: Int
    get() = when (this) {
        ArtifactKind.HAT -> R.drawable.item_hat
        ArtifactKind.LANTERN -> R.drawable.item_lantern
        ArtifactKind.MUSHROOM -> R.drawable.item_mushroom
        ArtifactKind.SCROLL -> R.drawable.item_scroll
        ArtifactKind.KEY -> R.drawable.item_key
        ArtifactKind.CHEST -> R.drawable.item_chest
    }

@get:StringRes
val ArtifactKind.labelRes: Int
    get() = when (this) {
        ArtifactKind.HAT -> R.string.artifact_hat
        ArtifactKind.LANTERN -> R.string.artifact_lantern
        ArtifactKind.MUSHROOM -> R.string.artifact_mushroom
        ArtifactKind.SCROLL -> R.string.artifact_scroll
        ArtifactKind.KEY -> R.string.artifact_key
        ArtifactKind.CHEST -> R.string.artifact_chest
    }

@get:DrawableRes
val GnomeKind.drawableRes: Int
    get() = when (this) {
        GnomeKind.WISE -> R.drawable.gnome_wise
        GnomeKind.CYBER -> R.drawable.gnome_cyber
    }
