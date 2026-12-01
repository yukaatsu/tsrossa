package com.yuka.musicplayer.ui.common

import androidx.compose.runtime.Immutable

@Immutable
internal data class StableList<T>(val items: List<T>) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is StableList<*>) return false
        return items === other.items || items == other.items
    }

    override fun hashCode(): Int = items.hashCode()
}

@Immutable
internal data class StableSet<T>(val items: Set<T>) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is StableSet<*>) return false
        return items === other.items || items == other.items
    }

    override fun hashCode(): Int = items.hashCode()
}

@Immutable
internal data class StableMap<K, V>(val items: Map<K, V>) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is StableMap<*, *>) return false
        return items === other.items || items == other.items
    }

    override fun hashCode(): Int = items.hashCode()
}

@Immutable
internal data class StableRef<T>(val value: T)
