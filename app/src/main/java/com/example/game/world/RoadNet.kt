package com.example.game.world

import com.example.game.world.CityLayout.RoadTier
import kotlin.math.*

/** The single road graph: drives the 3D road meshes, ground height, traffic, GPS and the map. */
object RoadNet {
    class Node(val x: Float, val z: Float) {
        var y = 0f
        val links = ArrayList<Edge>(4)
    }
    class Edge(val a: Int, val b: Int, val tier: RoadTier) {
        var bridge = false
        var urban = false
        val halfWidth: Float get() = when (tier) {
            RoadTier.HIGHWAY -> 10f
            RoadTier.AVENUE -> 8f
            RoadTier.LOCAL -> 6.5f
            RoadTier.RURAL -> 5f
        }
        var length = 0f
        fun other(n: Int) = if (n == a) b else a
    }
    class Hit(val edge: Edge, val dist: Float, val y: Float) {
        val halfWidth get() = edge.halfWidth
        val bridge get() = edge.bridge
        val urban get() = edge.urban
    }

    private class Spec(val tier: RoadTier, val curved: Boolean, val pts: IntArray)
    private val specs = ArrayList<Spec>()
    private fun road(tier: RoadTier, vararg pts: Int) { specs.add(Spec(tier, true, pts)) }
    private fun street(tier: RoadTier, vararg pts: Int) { specs.add(Spec(tier, false, pts)) }

    private fun defineRoads() {
        val h = RoadTier.HIGHWAY; val av = RoadTier.AVENUE; val lo = RoadTier.LOCAL; val ru = RoadTier.RURAL
        // Coastal highway ring (north, east, south-east, south, west)
        road(h, -1520,-1560, -1150,-1620, -780,-1530, -450,-1570, -150,-1500, 250,-1380, 620,-1560, 1100,-1550, 1500,-1570, 1600,-1380,
            1555,-1000, 1600,-650, 1590,-300, 1600,30, 1560,330, 1350,500, 1000,540, 640,700, 590,1100, 640,1400, 500,1550,
            150,1560, -150,1480, -420,1330, -600,1520, -880,1470, -1050,1250, -1300,1200, -1580,1180, -1600,900, -1500,620,
            -1580,280, -1500,-60, -1600,-430, -1540,-760, -1560,-1050, -1650,-1350, -1520,-1560)
        // Central north-south highway with the Grand Central Bridge
        street(h, -150,-1500, -150,-1200, -150,-900, -150,-600, -150,-300, -150,-40, -150,300)
        road(h, -150,300, -120,600, -200,950, -110,1220, -150,1480)
        // Eastern expressway with the East River Bridge
        road(h, 1100,-1550, 960,-1260, 1050,-900, 1020,-560, 990,-280)
        street(h, 990,-280, 1000,60)
        road(h, 1000,60, 1060,300, 1000,540)
        // Northern cross-country highway
        road(h, -150,-900, 150,-1010, 520,-900, 800,-860, 1050,-900, 1300,-960, 1555,-1000)
        // Southern cross-country road
        road(av, -1500,620, -1200,800, -960,880, -700,830, -400,690, -120,600, 150,660, 420,760, 640,700)

        // Ryons City street grid
        for (x in intArrayOf(-450, -300, 0, 150, 300, 450)) street(if (x == 0 || x == 300) av else lo, x,-900, x,-150)
        for (z in intArrayOf(-900, -750, -600, -450, -300, -150)) street(if (z == -600 || z == -300) av else lo, -450,z, 450,z)
        road(av, -450,-60, -280,-30, -80,-50, 200,-35, 450,-95, 560,-175, 830,-180, 990,-280)   // Riverside Drive
        street(lo, -450,-150, -450,-60); street(lo, 0,-150, 0,-45); street(lo, 300,-150, 300,-50)
        road(lo, 450,-600, 560,-640, 760,-700, 1020,-640)                                        // Sapphire Lake north road
        road(lo, 450,-300, 505,-295, 565,-255, 575,-175)
        // Northern residential
        road(lo, -300,-900, -330,-1020, -150,-1080, 150,-1100, 420,-1040, 450,-900)
        road(lo, 0,-900, 20,-1000, 0,-1200, -150,-1300)
        road(lo, 300,-900, 320,-1070, 400,-1250, 250,-1380)
        // Old town west + Mill Lane to the dam outflow bridge
        road(av, -450,-450, -520,-455, -640,-470, -760,-520, -810,-620, -790,-800, -800,-1000, -892,-1180)
        road(lo, -450,-750, -560,-800, -700,-860, -795,-900)

        // Dam crest road
        street(lo, -892,-1180, -735,-1180, -465,-1180, -308,-1180)
        road(lo, -308,-1180, -230,-1190, -150,-1200)
        // Highlands: switchbacks, viewpoints and Ridgeview loop
        road(ru, -892,-1180, -990,-1100, -960,-960, -1080,-900, -1040,-800, -1150,-800, -1340,-860, -1380,-1020, -1300,-1120,
            -1340,-1280, -1240,-1420, -1060,-1430, -780,-1530)
        road(ru, -790,-800, -880,-760, -1050,-700, -1010,-570, -880,-550, -810,-620)
        road(ru, -1340,-860, -1430,-760, -1420,-620, -1520,-540, -1600,-430)
        road(ru, -1340,-1280, -1500,-1330, -1650,-1350)

        // Silver Heights
        road(lo, 1050,-900, 1130,-1080, 1240,-1180, 1270,-1350, 1100,-1550)
        road(lo, 1130,-1080, 1250,-1040, 1270,-880, 1180,-760, 1020,-760)
        road(lo, 1270,-880, 1420,-860, 1500,-760, 1440,-660, 1600,-650)
        road(lo, 1020,-640, 1180,-660, 1200,-520, 1180,-380, 1300,-330, 1590,-300)
        road(lo, 1180,-760, 1180,-660)
        road(lo, 1420,-860, 1450,-930, 1555,-1000)
        road(lo, 1020,-430, 1200,-450)

        // Westbridge town
        for (x in intArrayOf(-1350, -1200, -1050, -900)) street(lo, x,0, x,300)
        street(av, -1350,150, -900,150); street(lo, -1350,0, -900,0); street(lo, -1350,300, -900,300)
        road(av, -1500,-60, -1420,20, -1350,0)
        road(av, -900,150, -780,220, -720,400, -760,600, -700,830)
        road(lo, -1350,300, -1370,450, -1500,620)
        road(lo, -1050,300, -1020,480, -1150,620, -1200,800)
        road(lo, -900,0, -780,-60, -620,-80, -450,-60)

        // South-West villages
        road(ru, -960,880, -940,960, -800,940, -700,830)
        road(ru, -940,960, -960,1130, -780,1180, -660,1260, -600,1520)
        road(ru, -780,1180, -640,1020, -400,1080, -180,1010)
        road(ru, -1200,800, -1140,900, -1180,1020, -1300,1200)
        road(ru, -1140,900, -1020,900, -960,880)
        road(ru, -660,1260, -500,1190, -420,1330)
        road(ru, -940,960, -1040,1130, -1050,1250)
        // Countryside dirt tracks
        road(ru, -400,690, -300,800, -350,1000, -180,1010)
        road(ru, 420,760, 360,900, 370,1150, 360,1350, 500,1550)
        road(ru, -110,1220, 60,1150, 360,1150)
        road(ru, 150,660, 130,780, 100,1000, 60,1150)

        // Harbor Key island
        road(lo, -1050,1250, -1130,1390, -1280,1540, -1420,1530)
        road(lo, -1420,1530, -1560,1540, -1580,1620, -1440,1660, -1300,1640, -1280,1540)

        // Southport: two bridges, ring grid and docks
        road(h, 1350,500, 1350,700, 1350,900)
        road(h, 640,1100, 760,1120, 900,1200)
        for (x in intArrayOf(900, 1050, 1200, 1350)) street(if (x == 1350) av else lo, x,900, x,1350)
        for (z in intArrayOf(900, 1050, 1200, 1350)) street(if (z == 1200) av else lo, 900,z, 1350,z)
        // Harbour Crescent: concentric quayside arcs give Southport its own shape
        for (r in intArrayOf(150, 270)) {
            val arc = IntArray(18) { i ->
                val t = (i / 2) / 8.0 * PI / 2
                if (i % 2 == 0) (1350 + cos(t) * r).roundToInt() else (1350 + sin(t) * r).roundToInt()
            }
            street(if (r == 270) av else lo, *arc)
        }
        for (deg in intArrayOf(0, 30, 60, 90)) {
            val t = deg * PI / 180
            street(lo, 1350,1350, (1350 + cos(t) * 270).roundToInt(), (1350 + sin(t) * 270).roundToInt())
        }
        road(lo, 1350,900, 1500,900, 1620,1050, 1620,1350)
        road(lo, 900,1350, 900,1500, 1000,1600, 1200,1640, 1350,1620)

        // Roundabout
        val ring = IntArray(34)
        for (i in 0..16) {
            val t = i / 16.0 * PI * 2
            ring[i * 2] = (TerrainSystem.ROUNDABOUT_X + cos(t) * TerrainSystem.ROUNDABOUT_RADIUS).roundToInt()
            ring[i * 2 + 1] = (TerrainSystem.ROUNDABOUT_Z + sin(t) * TerrainSystem.ROUNDABOUT_RADIUS).roundToInt()
        }
        specs.add(Spec(av, false, ring))
    }

    val nodes = ArrayList<Node>()
    val edges = ArrayList<Edge>()
    var prunedDeadEndMeters = 0f
        private set
    var droppedIslandEdges = 0
        private set

    private const val CELL = 80f
    private const val CN = 46
    private lateinit var grid: Array<ArrayList<Edge>>

    init {
        defineRoads()
        build()
    }

    private fun build() {
        class Seg(val ax: Float, val az: Float, val bx: Float, val bz: Float, val tier: RoadTier) {
            val cuts = ArrayList<Float>()
        }
        val segs = ArrayList<Seg>()
        for (s in specs) {
            val c = FloatArray(s.pts.size) { s.pts[it].toFloat() }
            val path = if (s.curved) TerrainSystem.smooth(c, false, 8) else c
            var i = 0
            while (i < path.size - 2) {
                val ax = path[i]; val az = path[i + 1]; val bx = path[i + 2]; val bz = path[i + 3]
                val n = ceil(hypot(bx - ax, bz - az) / 22f).toInt().coerceAtLeast(1)
                for (k in 0 until n) {
                    val t0 = k / n.toFloat(); val t1 = (k + 1) / n.toFloat()
                    segs.add(Seg(ax + (bx - ax) * t0, az + (bz - az) * t0, ax + (bx - ax) * t1, az + (bz - az) * t1, s.tier))
                }
                i += 2
            }
        }
        // split segments where they cross or touch
        for (i in segs.indices) {
            val p = segs[i]
            for (j in i + 1 until segs.size) {
                val q = segs[j]
                if (min(p.ax, p.bx) > max(q.ax, q.bx) + 1f || max(p.ax, p.bx) < min(q.ax, q.bx) - 1f) continue
                if (min(p.az, p.bz) > max(q.az, q.bz) + 1f || max(p.az, p.bz) < min(q.az, q.bz) - 1f) continue
                val rx = p.bx - p.ax; val rz = p.bz - p.az; val sx = q.bx - q.ax; val sz = q.bz - q.az
                val den = rx * sz - rz * sx
                if (abs(den) < 1e-3f) continue
                val t = ((q.ax - p.ax) * sz - (q.az - p.az) * sx) / den
                val u = ((q.ax - p.ax) * rz - (q.az - p.az) * rx) / den
                if (t in -0.02f..1.02f && u in -0.02f..1.02f) {
                    p.cuts.add(t.coerceIn(0f, 1f)); q.cuts.add(u.coerceIn(0f, 1f))
                }
            }
        }
        val pos = ArrayList<FloatArray>()
        val lookup = HashMap<Long, MutableList<Int>>()
        fun key(i: Int, j: Int) = (i.toLong() shl 32) xor (j.toLong() and 0xffffffffL)
        fun nodeAt(x: Float, z: Float): Int {
            val i = floor(x / 8f).toInt(); val j = floor(z / 8f).toInt()
            for (di in -1..1) for (dj in -1..1) lookup[key(i + di, j + dj)]?.forEach {
                if (hypot(pos[it][0] - x, pos[it][1] - z) < 6f) return it
            }
            pos.add(floatArrayOf(x, z))
            lookup.getOrPut(key(i, j)) { mutableListOf() }.add(pos.size - 1)
            return pos.size - 1
        }
        val links = HashMap<Long, RoadTier>()
        fun link(a: Int, b: Int, tier: RoadTier) {
            if (a == b) return
            val k = key(min(a, b), max(a, b))
            val old = links[k]
            if (old == null || tier.ordinal < old.ordinal) links[k] = tier
        }
        for (s in segs) {
            val ts = (s.cuts + 0f + 1f).sorted()
            var prev = nodeAt(s.ax, s.az)
            for (t in ts) {
                val n = nodeAt(s.ax + (s.bx - s.ax) * t, s.az + (s.bz - s.az) * t)
                link(prev, n, s.tier)
                prev = n
            }
        }
        val adj = HashMap<Int, MutableSet<Int>>()
        for (k in links.keys) {
            val a = (k shr 32).toInt(); val b = k.toInt()
            adj.getOrPut(a) { mutableSetOf() }.add(b); adj.getOrPut(b) { mutableSetOf() }.add(a)
        }
        fun unlink(a: Int, b: Int) { adj[a]?.remove(b); adj[b]?.remove(a); links.remove(key(min(a, b), max(a, b))) }
        fun addLink(a: Int, b: Int, t: RoadTier) {
            link(a, b, t); adj.getOrPut(a) { mutableSetOf() }.add(b); adj.getOrPut(b) { mutableSetOf() }.add(a)
        }
        // snap loose road ends onto a neighbouring road
        for (end in adj.keys.filter { adj[it]!!.size == 1 }) {
            val near = adj[end]!!.first()
            val excluded = adj[near]!! + near + end
            var best = 45f; var target = -1
            for (i in pos.indices) {
                if (i in excluded || adj[i].isNullOrEmpty()) continue
                val d = hypot(pos[i][0] - pos[end][0], pos[i][1] - pos[end][1])
                if (d < best) { best = d; target = i }
            }
            if (target >= 0) addLink(end, target, links[key(min(end, near), max(end, near))]!!)
        }
        // remove the middle of the roundabout
        for (k in links.keys.toList()) {
            val a = (k shr 32).toInt(); val b = k.toInt()
            val mx = (pos[a][0] + pos[b][0]) / 2f; val mz = (pos[a][1] + pos[b][1]) / 2f
            if (hypot(mx - TerrainSystem.ROUNDABOUT_X, mz - TerrainSystem.ROUNDABOUT_Z) < TerrainSystem.ROUNDABOUT_RADIUS - 5f) unlink(a, b)
        }
        // no road may stop dead: trim any remaining tail back to its junction
        val queue = ArrayDeque(adj.keys.filter { adj[it]!!.size == 1 })
        while (queue.isNotEmpty()) {
            val n = queue.removeFirst()
            if (adj[n]?.size != 1) continue
            val m = adj[n]!!.first()
            prunedDeadEndMeters += hypot(pos[n][0] - pos[m][0], pos[n][1] - pos[m][1])
            unlink(n, m)
            if (adj[m]?.size == 1) queue.add(m)
        }
        // keep the largest connected network
        val comp = HashMap<Int, Int>()
        val sizes = ArrayList<Int>()
        for (start in adj.keys) {
            if (adj[start]!!.isEmpty() || start in comp) continue
            val id = sizes.size; var count = 0
            val stack = ArrayDeque<Int>(); stack.add(start); comp[start] = id
            while (stack.isNotEmpty()) {
                val n = stack.removeLast(); count++
                for (m in adj[n]!!) if (m !in comp) { comp[m] = id; stack.add(m) }
            }
            sizes.add(count)
        }
        val main = sizes.indices.maxByOrNull { sizes[it] } ?: 0
        val remap = HashMap<Int, Int>()
        for ((k, tier) in links) {
            val a = (k shr 32).toInt(); val b = k.toInt()
            if (comp[a] != main) { droppedIslandEdges++; continue }
            fun id(o: Int) = remap.getOrPut(o) { nodes.add(Node(pos[o][0], pos[o][1])); nodes.size - 1 }
            val e = Edge(id(a), id(b), tier)
            val na = nodes[e.a]; val nb = nodes[e.b]
            e.length = hypot(na.x - nb.x, na.z - nb.z)
            val mx = (na.x + nb.x) / 2f; val mz = (na.z + nb.z) / 2f
            e.bridge = TerrainSystem.waterDistance(mx, mz) < 1f ||
                TerrainSystem.waterDistance(na.x, na.z) < 1f || TerrainSystem.waterDistance(nb.x, nb.z) < 1f
            e.urban = tier != RoadTier.RURAL && TerrainSystem.FLAT_ZONES.take(5).any { hypot(mx - it[0], mz - it[1]) < it[2] }
            edges.add(e); na.links.add(e); nb.links.add(e)
        }
        solveHeights()
        grid = Array(CN * CN) { ArrayList() }
        for (e in edges) {
            val na = nodes[e.a]; val nb = nodes[e.b]
            for (i in cell(min(na.x, nb.x) - 45f)..cell(max(na.x, nb.x) + 45f))
                for (j in cell(min(na.z, nb.z) - 45f)..cell(max(na.z, nb.z) + 45f)) grid[j * CN + i].add(e)
        }
    }

    private fun cell(v: Float) = ((v + 1840f) / CELL).toInt().coerceIn(0, CN - 1)

    /** Road deck heights: follow terrain, level bridge decks, smooth ramps and limited gradients. */
    private fun solveHeights() {
        val fixed = BooleanArray(nodes.size)
        val natural = FloatArray(nodes.size)
        val t = TerrainSystem
        for ((i, n) in nodes.withIndex()) {
            natural[i] = max(-0.35f, t.naturalHeight(n.x, n.z)) + 0.35f
            n.y = natural[i]
            if (t.waterDistance(n.x, n.z) < 3f) { n.y = 2.2f; fixed[i] = true }
            if (abs(n.z - t.DAM_Z) < 4f && n.x in (t.DAM_WEST_RAMP_START_X - 4f)..(t.DAM_EAST_RAMP_END_X + 4f)) {
                val f = when {
                    n.x < t.DAM_X - t.DAM_HALF_W -> (n.x - t.DAM_WEST_RAMP_START_X) / (t.DAM_X - t.DAM_HALF_W - t.DAM_WEST_RAMP_START_X)
                    n.x > t.DAM_X + t.DAM_HALF_W -> (t.DAM_EAST_RAMP_END_X - n.x) / (t.DAM_EAST_RAMP_END_X - t.DAM_X - t.DAM_HALF_W)
                    else -> 1f
                }
                n.y = t.DAM_CREST_Y * f.coerceIn(0f, 1f); fixed[i] = true
            }
        }
        repeat(80) {
            for ((i, n) in nodes.withIndex()) {
                if (fixed[i] || n.links.isEmpty()) continue
                var sum = 0f
                for (e in n.links) sum += nodes[e.other(i)].y
                n.y = sum / n.links.size * 0.93f + natural[i] * 0.07f
            }
        }
        repeat(600) {
            for (e in edges) {
                val a = nodes[e.a]; val b = nodes[e.b]
                val limit = e.length * 0.13f
                val over = abs(b.y - a.y) - limit
                if (over <= 0f) continue
                val s = if (b.y > a.y) over else -over
                if (!fixed[e.a] && !fixed[e.b]) { a.y += s / 2f; b.y -= s / 2f }
                else if (!fixed[e.a]) a.y += s else if (!fixed[e.b]) b.y -= s
            }
        }
    }

    /** True when any road surface, widened by [margin], covers the point (unlike [nearest], wide roads count). */
    fun covers(x: Float, z: Float, margin: Float): Boolean {
        for (e in grid[cell(z) * CN + cell(x)]) {
            val a = nodes[e.a]; val b = nodes[e.b]
            val dx = b.x - a.x; val dz = b.z - a.z
            val l = dx * dx + dz * dz
            val t = if (l < 1e-4f) 0f else (((x - a.x) * dx + (z - a.z) * dz) / l).coerceIn(0f, 1f)
            if (hypot(x - a.x - dx * t, z - a.z - dz * t) < e.halfWidth + margin) return true
        }
        return false
    }

    /** Closest road centre line within [maxDist] (maxDist <= 45). */
    fun nearest(x: Float, z: Float, maxDist: Float): Hit? {
        var best = maxDist
        var found: Edge? = null
        var bt = 0f
        for (e in grid[cell(z) * CN + cell(x)]) {
            val a = nodes[e.a]; val b = nodes[e.b]
            val dx = b.x - a.x; val dz = b.z - a.z
            val l = dx * dx + dz * dz
            val t = if (l < 1e-4f) 0f else (((x - a.x) * dx + (z - a.z) * dz) / l).coerceIn(0f, 1f)
            val d = hypot(x - a.x - dx * t, z - a.z - dz * t)
            if (d < best) { best = d; found = e; bt = t }
        }
        val e = found ?: return null
        return Hit(e, best, nodes[e.a].y + (nodes[e.b].y - nodes[e.a].y) * bt)
    }
}
