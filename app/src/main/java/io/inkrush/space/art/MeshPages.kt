package io.inkrush.space.art

// Split only at independent primitive boundaries. Indices never change during play.
internal class MeshPage(val first: Int,val vertices: Int,val indices: ShortArray) {
    fun active(count: Int) = first<count
}

internal class MeshPages(vertices: Int, grid: ShortArray?, cuts: IntArray) : ArrayList<MeshPage>() {
    private var previous=0
    init {
        var first=0
        var start=0
        for (end in cuts+vertices) {
            val size=end-first
            require(size in 1..65535)
            val indices=when {
                grid==null -> {
                    require(size%3==0)
                    ShortArray(size) { it.toShort() }
                }
                cuts.isEmpty() -> grid
                else -> {
                    var stop=start
                    while (stop<grid.size && (grid[stop].toInt() and 65535)<end) stop++
                    require(stop>start && stop%3==0)
                    val local=ShortArray(stop-start) {
                        val index=(grid[start+it].toInt() and 65535)-first
                        require(index in 0 until size)
                        index.toShort()
                    }
                    start=stop
                    local
                }
            }
            add(MeshPage(first,size,indices))
            first=end
        }
        if (grid!=null && cuts.isNotEmpty()) require(start==grid.size)
    }

    // PICO rotates native buffers. Always send complete pages from our clean
    // staging array, including the unused tail of a partially filled page.
    fun finish(data: FloatArray,used: Int) {
        if (previous>used) data.fill(0f,used,previous)
        previous=used
    }
}
