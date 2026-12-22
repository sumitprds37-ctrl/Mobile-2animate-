package com.futureanimate.studio

import android.app.Activity
import android.os.Bundle
import android.graphics.*
import android.content.*
import android.net.Uri
import android.view.*
import android.widget.*
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.io.*

data class Stroke(val path: Path, val color: Int, val width: Float)
data class Frame(val strokes: MutableList<Stroke> = mutableListOf())
data class AnimLayer(val name: String, val frames: MutableList<Frame> = mutableListOf())
data class SymbolAsset(val name: String, val strokes: List<Stroke>)

class MainActivity : Activity() {
    private val layers = mutableListOf<AnimLayer>()
    private val symbols = mutableListOf<SymbolAsset>()
    private var currentLayer = 0
    private var currentFrame = 0
    private var fps = 12
    private var onion = true
    private var activeColor = Color.BLACK
    private var brushSize = 7f
    private var brushMode = "Pencil"
    private lateinit var canvasView: AnimationCanvas
    private lateinit var status: TextView
    private lateinit var timeline: LinearLayout
    private lateinit var layerLabel: TextView
    private val pickBrush = 41
    private val pickProject = 42

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        layers.add(AnimLayer("Layer 1", mutableListOf(Frame())))
        buildUi()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(24, 26, 36))
            setPadding(8, 6, 8, 6)
        }
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val title = TextView(this).apply {
            text = "Future Animate Studio  2.0"
            textSize = 18f; setTextColor(Color.WHITE); setPadding(5, 8, 5, 8)
        }
        header.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        addButton(header, "Save") { saveProject() }
        addButton(header, "Open") { openProject() }
        root.addView(header)

        val tools1 = horizontal()
        listOf("Pencil", "Brush", "Eraser", "Red", "Blue", "Black", "Undo", "Clear").forEach { t ->
            addButton(tools1, t) {
                when(t) {
                    "Pencil", "Brush", "Eraser" -> { brushMode = t; canvasView.setBrush(activeColor, brushSize, brushMode) }
                    "Red" -> setColor(Color.RED)
                    "Blue" -> setColor(Color.BLUE)
                    "Black" -> setColor(Color.BLACK)
                    "Undo" -> canvasView.undo()
                    "Clear" -> canvasView.clearCurrent()
                }
            }
        }
        root.addView(tools1)

        val tools2 = horizontal()
        addButton(tools2, "Brush size −") { brushSize = (brushSize - 2).coerceAtLeast(1f); refreshBrush() }
        addButton(tools2, "Brush size +") { brushSize = (brushSize + 2).coerceAtMost(80f); refreshBrush() }
        addButton(tools2, "Onion: ON") { onion = !onion; canvasView.onionSkin = onion; (it as Button).text = if(onion) "Onion: ON" else "Onion: OFF"; canvasView.invalidate() }
        addButton(tools2, "Add brush") { pickCustomBrush() }
        addButton(tools2, "Symbol") { createSymbol() }
        addButton(tools2, "Symbols") { showSymbols() }
        root.addView(tools2)

        canvasView = AnimationCanvas(this)
        canvasView.setBrush(activeColor, brushSize, brushMode)
        canvasView.getFrame = { layers[currentLayer].frames[currentFrame] }
        canvasView.getPreviousFrame = {
            if (currentFrame > 0) layers[currentLayer].frames[currentFrame - 1] else null
        }
        root.addView(canvasView, LinearLayout.LayoutParams(-1, 0, 1f).apply {
            topMargin = 8; bottomMargin = 8
        })

        status = TextView(this).apply {
            text = "Frame 1 / 1   •   FPS 12"
            setTextColor(Color.LTGRAY); textSize = 12f; setPadding(4, 3, 4, 3)
        }
        root.addView(status)

        val frameControls = horizontal()
        addButton(frameControls, "◀") { changeFrame(-1) }
        addButton(frameControls, "＋ Frame") { addFrame() }
        addButton(frameControls, "Duplicate") { duplicateFrame() }
        addButton(frameControls, "Delete") { deleteFrame() }
        addButton(frameControls, "▶") { changeFrame(1) }
        addButton(frameControls, "FPS") { chooseFps() }
        root.addView(frameControls)

        val layerControls = horizontal()
        layerLabel = TextView(this).apply {
            text = "Layer 1"; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        }
        layerControls.addView(layerLabel, LinearLayout.LayoutParams(0, 44, 1f))
        addButton(layerControls, "+ Layer") { addLayer() }
        addButton(layerControls, "Next Layer") { currentLayer = (currentLayer + 1) % layers.size; refreshAll() }
        root.addView(layerControls)

        val tweenControls = horizontal()
        addButton(tweenControls, "Classic Tween") { makeTween("CLASSIC") }
        addButton(tweenControls, "Motion Tween") { makeTween("MOTION") }
        addButton(tweenControls, "Shape Tween") { makeTween("SHAPE") }
        root.addView(tweenControls)

        timeline = horizontal()
        root.addView(timeline)
        refreshAll()
        setContentView(root)
    }

    private fun horizontal() = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    private fun addButton(row: LinearLayout, label: String, action: (Button) -> Unit) {
        val b = Button(this).apply {
            text = label; textSize = 9f; isAllCaps = false
            setPadding(1, 1, 1, 1)
            setOnClickListener { action(this) }
        }
        row.addView(b, LinearLayout.LayoutParams(0, 42, 1f).apply { setMargins(1, 1, 1, 1) })
    }

    private fun setColor(c: Int) { activeColor = c; brushMode = "Brush"; refreshBrush() }
    private fun refreshBrush() { canvasView.setBrush(activeColor, brushSize, brushMode) }

    private fun refreshAll() {
        currentLayer = currentLayer.coerceIn(0, layers.lastIndex)
        currentFrame = currentFrame.coerceIn(0, layers[currentLayer].frames.lastIndex)
        layerLabel.text = layers[currentLayer].name
        status.text = "Frame ${currentFrame + 1} / ${layers[currentLayer].frames.size}   •   FPS $fps   •   ${symbols.size} symbols"
        canvasView.invalidate()
        timeline.removeAllViews()
        layers[currentLayer].frames.forEachIndexed { index, _ ->
            val b = Button(this).apply {
                text = "${index + 1}"; textSize = 10f; isAllCaps = false
                setBackgroundColor(if(index == currentFrame) Color.rgb(112,96,230) else Color.LTGRAY)
                setTextColor(if(index == currentFrame) Color.WHITE else Color.BLACK)
                setOnClickListener { currentFrame = index; refreshAll() }
            }
            timeline.addView(b, LinearLayout.LayoutParams(42, 38).apply { setMargins(2, 2, 2, 2) })
        }
    }

    private fun changeFrame(delta: Int) {
        currentFrame = (currentFrame + delta).coerceIn(0, layers[currentLayer].frames.lastIndex)
        refreshAll()
    }
    private fun addFrame() {
        layers[currentLayer].frames.add(Frame()); currentFrame = layers[currentLayer].frames.lastIndex; refreshAll()
    }
    private fun duplicateFrame() {
        val copy = layers[currentLayer].frames[currentFrame].deepCopy()
        layers[currentLayer].frames.add(currentFrame + 1, copy); currentFrame++; refreshAll()
    }
    private fun deleteFrame() {
        val frames = layers[currentLayer].frames
        if (frames.size > 1) { frames.removeAt(currentFrame); currentFrame = currentFrame.coerceAtMost(frames.lastIndex) }
        refreshAll()
    }
    private fun addLayer() {
        val layer = AnimLayer("Layer ${layers.size + 1}", mutableListOf(Frame()))
        layers.add(layer); currentLayer = layers.lastIndex; currentFrame = 0; refreshAll()
    }
    private fun chooseFps() {
        val values = arrayOf("8 FPS", "12 FPS", "15 FPS", "24 FPS", "30 FPS")
        AlertDialog.Builder(this).setTitle("Frame rate").setItems(values) { _, which ->
            fps = listOf(8,12,15,24,30)[which]; refreshAll()
        }.show()
    }
    private fun makeTween(kind: String) {
        val frames = layers[currentLayer].frames
        if (frames.size < 2) {
            Toast.makeText(this, "Tween ke liye kam se kam 2 frames banayein", Toast.LENGTH_LONG).show()
            return
        }
        val start = currentFrame
        val end = (start + 5).coerceAtMost(frames.lastIndex)
        if (end == start) return
        val source = frames[start].deepCopy()
        val target = frames[end].deepCopy()
        for (i in start + 1 until end) {
            val t = (i - start).toFloat() / (end - start)
            frames[i] = when(kind) {
                "SHAPE" -> interpolateShape(source, target, t)
                else -> interpolateTransform(source, target, t)
            }
        }
        refreshAll()
        Toast.makeText(this, "$kind tween span created. Start aur end frames par drawing/position adjust karein.", Toast.LENGTH_LONG).show()
    }
    private fun interpolateTransform(a: Frame, b: Frame, t: Float): Frame {
        // Approximate classic/motion tween: interpolates matching stroke point coordinates.
        val out = Frame()
        val count = minOf(a.strokes.size, b.strokes.size)
        for (s in 0 until count) {
            val pa = a.strokes[s].path.approximate(0.5f)
            val pb = b.strokes[s].path.approximate(0.5f)
            val path = interpolatePaths(pa, pb, t)
            out.strokes.add(Stroke(path, a.strokes[s].color, a.strokes[s].width + (b.strokes[s].width-a.strokes[s].width)*t))
        }
        return out
    }
    private fun interpolateShape(a: Frame, b: Frame, t: Float): Frame {
        // Shape tween uses the same point interpolation foundation; matching paths are required.
        return interpolateTransform(a, b, t)
    }
    private fun interpolatePaths(a: FloatArray, b: FloatArray, t: Float): Path {
        val p = Path()
        val n = minOf(a.size, b.size) / 3
        if (n <= 0) return p
        for (i in 0 until n) {
            val ax = a[i*3+1]; val ay = a[i*3+2]
            val bx = b[i*3+1]; val by = b[i*3+2]
            val x = ax + (bx-ax)*t; val y = ay + (by-ay)*t
            if (i == 0) p.moveTo(x,y) else p.lineTo(x,y)
        }
        return p
    }
    private fun createSymbol() {
        val frame = layers[currentLayer].frames[currentFrame]
        if (frame.strokes.isEmpty()) { Toast.makeText(this, "Pehle canvas par drawing karein", Toast.LENGTH_SHORT).show(); return }
        val name = "Symbol ${symbols.size + 1}"
        symbols.add(SymbolAsset(name, frame.strokes.map { it.copy(path = Path(it.path)) }))
        Toast.makeText(this, "$name Library mein save hua", Toast.LENGTH_SHORT).show()
        refreshAll()
    }
    private fun showSymbols() {
        val names = symbols.map { it.name }.toTypedArray()
        if (names.isEmpty()) { Toast.makeText(this, "Symbol Library khali hai", Toast.LENGTH_SHORT).show(); return }
        AlertDialog.Builder(this).setTitle("Symbol Library").setItems(names) { _, which ->
            val copy = symbols[which].strokes.map { it.copy(path = Path(it.path)) }
            layers[currentLayer].frames[currentFrame].strokes.addAll(copy)
            canvasView.invalidate()
        }.setNegativeButton("Close", null).show()
    }

    private fun pickCustomBrush() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            type = "image/*"; addCategory(Intent.CATEGORY_OPENABLE)
        }
        startActivityForResult(intent, pickBrush)
    }
    private fun openProject() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            type = "application/json"; addCategory(Intent.CATEGORY_OPENABLE)
        }
        startActivityForResult(intent, pickProject)
    }
    private fun saveProject() {
        // Save editable project geometry as JSON through Android's create-document picker.
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "FutureAnimateProject.json")
        }
        pendingSave = true
        startActivityForResult(intent, 43)
    }
    private var pendingSave = false

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        val uri = data.data!!
        when(requestCode) {
            pickBrush -> {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                Toast.makeText(this, "Brush image selected. Texture stamping will be added in brush-engine update.", Toast.LENGTH_LONG).show()
            }
            pickProject -> loadJson(uri)
            43 -> writeJson(uri)
        }
    }

    private fun writeJson(uri: Uri) {
        try {
            val root = JSONObject()
            root.put("version", 2); root.put("fps", fps)
            val layerArray = JSONArray()
            layers.forEach { layer ->
                val lo = JSONObject().put("name", layer.name)
                val framesArray = JSONArray()
                layer.frames.forEach { frame ->
                    val strokesArray = JSONArray()
                    frame.strokes.forEach { stroke ->
                        val pts = stroke.path.approximate(0.5f)
                        val pointArray = JSONArray()
                        pts.forEach { pointArray.put(point.toDouble()) }
                        strokesArray.put(JSONObject().put("color", stroke.color).put("width", stroke.width).put("points", pointArray))
                    }
                    framesArray.put(JSONObject().put("strokes", strokesArray))
                }
                lo.put("frames", framesArray); layerArray.put(lo)
            }
            root.put("layers", layerArray)
            contentResolver.openOutputStream(uri)?.use { it.write(root.toString(2).toByteArray()) }
            Toast.makeText(this, "Project saved", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) { Toast.makeText(this, "Save error: ${e.message}", Toast.LENGTH_LONG).show() }
    }
    private fun loadJson(uri: Uri) {
        try {
            val text = contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
            val obj = JSONObject(text)
            val loaded = mutableListOf<AnimLayer>()
            val la = obj.getJSONArray("layers")
            for (i in 0 until la.length()) {
                val lo = la.getJSONObject(i); val frames = mutableListOf<Frame>()
                val fa = lo.getJSONArray("frames")
                for (j in 0 until fa.length()) {
                    val frame = Frame(); val sa = fa.getJSONObject(j).getJSONArray("strokes")
                    for (k in 0 until sa.length()) {
                        val so = sa.getJSONObject(k); val arr = so.getJSONArray("points")
                        val path = Path()
                        var first = true
                        var index = 0
                        while (index + 2 < arr.length()) {
                            val x = arr.getDouble(index + 1).toFloat()
                            val y = arr.getDouble(index + 2).toFloat()
                            if (first) { path.moveTo(x,y); first = false } else path.lineTo(x,y)
                            index += 3
                        }
                        frame.strokes.add(Stroke(path, so.getInt("color"), so.getDouble("width").toFloat()))
                    }
                    frames.add(frame)
                }
                loaded.add(AnimLayer(lo.getString("name"), if(frames.isEmpty()) mutableListOf(Frame()) else frames))
            }
            if (loaded.isNotEmpty()) { layers.clear(); layers.addAll(loaded); currentLayer=0; currentFrame=0 }
            fps = obj.optInt("fps", 12); refreshAll()
            Toast.makeText(this, "Project opened", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) { Toast.makeText(this, "Open error: ${e.message}", Toast.LENGTH_LONG).show() }
    }
}

private fun Frame.deepCopy() = Frame(strokes.map { it.copy(path = Path(it.path)) }.toMutableList())

class AnimationCanvas(context: Context) : View(context) {
    var getFrame: (() -> Frame)? = null
    var getPreviousFrame: (() -> Frame?)? = null
    var onionSkin = true
    private var color = Color.BLACK
    private var widthPx = 7f
    private var mode = "Pencil"
    private var active: Path? = null
    private val undoStack = mutableListOf<Stroke>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    init { setBackgroundColor(Color.WHITE); isFocusable = true }
    fun setBrush(c: Int, w: Float, m: String) { color=c; widthPx=w; mode=m }
    fun undo() {
        val f = getFrame?.invoke() ?: return
        if (f.strokes.isNotEmpty()) { undoStack.add(f.strokes.removeAt(f.strokes.lastIndex)); invalidate() }
    }
    fun clearCurrent() { getFrame?.invoke()?.strokes?.clear(); undoStack.clear(); invalidate() }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (onionSkin) getPreviousFrame?.invoke()?.strokes?.forEach {
            paint.color = Color.argb(65, 255, 40, 80); paint.strokeWidth=it.width
            canvas.drawPath(it.path, paint)
        }
        getFrame?.invoke()?.strokes?.forEach { drawStroke(canvas,it) }
        active?.let {
            paint.color = if(mode=="Eraser") Color.WHITE else color
            paint.strokeWidth = if(mode=="Eraser") widthPx*2.5f else widthPx
            canvas.drawPath(it,paint)
        }
    }
    private fun drawStroke(canvas: Canvas, s: Stroke) {
        paint.color=s.color; paint.strokeWidth=s.width; canvas.drawPath(s.path,paint)
    }
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when(event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                active=Path().apply { moveTo(event.x,event.y) }
                invalidate(); return true
            }
            MotionEvent.ACTION_MOVE -> {
                val p=active ?: return true
                for(i in 0 until event.historySize) p.lineTo(event.getHistoricalX(i),event.getHistoricalY(i))
                p.lineTo(event.x,event.y); invalidate(); return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                active?.let { p ->
                    val c=if(mode=="Eraser") Color.WHITE else color
                    val w=if(mode=="Eraser") widthPx*2.5f else widthPx
                    getFrame?.invoke()?.strokes?.add(Stroke(Path(p),c,w))
                }
                active=null; invalidate(); performClick(); return true
            }
        }
        return true
    }
    override fun performClick(): Boolean { super.performClick(); return true }
}
