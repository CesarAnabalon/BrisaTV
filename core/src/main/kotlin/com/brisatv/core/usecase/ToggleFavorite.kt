package com.brisatv.core.usecase

import com.brisatv.core.port.FavoritesRepository

class ToggleFavorite(private val favorites: FavoritesRepository) {
    suspend operator fun invoke(channelId: String) =
        favorites.update { if (channelId in it) it - channelId else it + channelId }
}
