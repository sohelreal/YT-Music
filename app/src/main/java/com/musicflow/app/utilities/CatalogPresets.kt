package com.musicflow.app.utilities

import com.musicflow.app.domain.CategoryPreset

object CatalogPresets {
    val homeFeeds: List<CategoryPreset> = listOf(
        CategoryPreset("trending", "Trending Hits", "top trending music official video 2026"),
        CategoryPreset("bangla_music", "Popular Bengali Music", "popular bangla song official music video"),
        CategoryPreset("hindi_music", "Bollywood & Hindi Hits", "latest hindi bollywood hit songs official"),
        CategoryPreset("english_music", "English Pop & Hits", "latest popular english pop songs official"),
        CategoryPreset("bangla_natok", "Bengali Natok & Drama", "new bangla natok full drama"),
        CategoryPreset("islamic", "Islamic Nasheed & Lectures", "popular islamic nasheed gojol lecture"),
        CategoryPreset("podcasts", "Motivational & Career Podcasts", "career development motivational podcast full"),
        CategoryPreset("tech", "Technology & AI", "latest technology smartphone review ai tutorial"),
        CategoryPreset("documentaries", "Documentaries", "full documentary science history nature"),
        CategoryPreset("kids", "Kids & Family", "kids educational songs rhymes stories")
    )

    val worldMusicCharts: List<CategoryPreset> = listOf(
        CategoryPreset("global", "Global Latest Hits", "world latest popular hit songs 2026 official"),
        CategoryPreset("bd", "Bangladesh / বাংলা গান", "latest bangla song official music video"),
        CategoryPreset("rabindra", "রবীন্দ্র ও আধুনিক", "bangla adhunik rabindra sangeet hit song"),
        CategoryPreset("bollywood", "Bollywood / Hindi", "latest bollywood romantic hit songs official"),
        CategoryPreset("english", "English Top 40", "top 40 english pop hits official music"),
        CategoryPreset("punjabi", "Punjabi Hits", "latest punjabi hit songs official video"),
        CategoryPreset("kpop", "K-Pop Hits", "latest popular kpop official music video"),
        CategoryPreset("arabic", "Arabic & Sufi", "popular arabic music sufi qawwali"),
        CategoryPreset("islamic_song", "Islamic Gojol & Nasheed", "bangla islamic gojol nasheed official"),
        CategoryPreset("chill", "Acoustic & Chill", "relaxing acoustic lofi chill music")
    )

    val videoCategories: List<CategoryPreset> = listOf(
        CategoryPreset("v_natok", "বাংলা নাটক (Bangla Natok)", "new bangla natok full drama hd"),
        CategoryPreset("v_bangla_movie", "বাংলা সিনেমা", "bangla full movie official hd"),
        CategoryPreset("v_hindi_movie", "Hindi Movies & Drama", "hindi full movie drama episode"),
        CategoryPreset("v_english_movie", "English Movies", "english full movie official hd"),
        CategoryPreset("v_islamic_talk", "ইসলামিক আলোচনা", "bangla islamic lecture motivational speech"),
        CategoryPreset("v_tech", "Technology", "latest tech gadgets software tutorial"),
        CategoryPreset("v_career", "Career & English", "spoken english interview career development"),
        CategoryPreset("v_podcast", "Podcasts", "full podcast motivational interview"),
        CategoryPreset("v_doc", "Documentaries", "full length documentary science nature"),
        CategoryPreset("v_kids", "Kids & Cartoons", "kids learning stories songs cartoons")
    )

    val searchSuggestions: List<String> = listOf(
        "Latest English Pop Hits",
        "বাংলা আধুনিক গান",
        "Bangla New Natok",
        "Bollywood Romantic Hits",
        "Islamic Gojol",
        "Rabindra Sangeet",
        "Tech Review 2026",
        "Motivational Podcast"
    )
}
