package dev.dynamicisland

/** Everything the island UI can ask the service to do. */
interface IslandHost {
    fun tap()
    fun expand()
    fun collapse()
    fun playPause()
    fun next()
    fun previous()
    fun seek(fraction: Float)
    fun seekTo(timeMs: Long)
    fun switchSource()
    fun openPage(page: IslandPage)
    fun back()
    fun startTimer(minutes: Int)
    fun toggleTimer()
    fun stopTimer()
    fun silenceTimer()
    fun toggleSetting(setting: Setting)
    fun checkUpdate()
    fun installUpdate()
    fun openShelfItem(item: ShelfItem)
    fun shareShelfItem(item: ShelfItem)
    fun removeShelfItem(item: ShelfItem)
    fun scanQr()
}
