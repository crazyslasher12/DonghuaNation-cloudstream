package com.crazyslasher.donghuanation

import android.content.Context
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin
import com.lagradost.cloudstream3.plugins.Plugin

@CloudstreamPlugin
class DonghuaNationPlugin : Plugin() {
    override fun load(context: Context) {
        registerMainAPI(DonghuaNationProvider())
        registerMainAPI(AnimeGGPort())
        registerMainAPI(AnimeHeavenPort())
        registerMainAPI(AnimeParadisePort())
        registerMainAPI(AnimeXPort())
        registerMainAPI(LMAnimePort())
        registerMainAPI(LuciferDonghuaPort())
    }
}
