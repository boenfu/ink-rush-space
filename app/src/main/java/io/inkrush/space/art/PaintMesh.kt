package io.inkrush.space.art

import io.inkrush.space.BuildConfig
import com.pico.spatial.core.ecs.BoundingBox
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.Vector3 as V

// Keep fixed storage. Only the two large, variable-size opaque batches have multiple pages.
class PaintMesh(
    root: Entity, name: String, vertices: Int, grid: ShortArray? = null, transparent: Boolean = false,
    atlas: TextureResource? = null, triangles: Int = 9216, cuts: IntArray = intArrayOf()
) {
    companion object {
        internal var sent = 0
    }
    private val stride = if(atlas==null) 7 else 9
    private val data = FloatArray(vertices*stride)
    // The renderer consumes updated vertex and index buffers independently.
    // Static indices keep one frame of paint from connecting to the next frame.
    private val upload = if (grid==null) FloatArray(triangles*3*7) else data
    private val pages = MeshPages(upload.size/stride,grid,cuts)
    var count = 0
        private set
    private var used = 0

    private val material = if (atlas!=null) UnlitMaterial.create(BlendingMode.MASKED).apply {
        setApplyToneMapping(false)
        setBaseColorTexture(atlas)
        setCullingMode(MaterialCullingMode.NONE)
        setOpacityThreshold(.44f)
    } else if (transparent) UnlitMaterial.create(BlendingMode.TRANSPARENT).apply {
        setCullingMode(MaterialCullingMode.NONE)
        setApplyToneMapping(false)
        setDepthWrite(false)
    } else pigment()

    private inner class Surface(root: Entity, val page: MeshPage, atlas: TextureResource?, name: String) {
        private val first = page.first*stride
        private val length = page.vertices*stride
        private val writer = RawMeshBufferWriter {
            it.asFloatBuffer().put(upload,first,length)
            true
        }
        private val mesh: MeshResource
        private val node: Entity
        private var visible=false
        init {
            val indices = page.indices
            val indexCount = indices.size
            val descriptor = RawMeshDescriptorBuilder().use { b ->
                b.streamLayout(RawMeshStreamLayout(bufferSlot=0,stride=stride*4))
                    .streamAttribute(RawMeshStreamAttribute(MeshVertexAttribute.POSITION,MeshVertexAttributeType.FLOAT3))
                    .streamAttribute(RawMeshStreamAttribute(MeshVertexAttribute.COLOR,MeshVertexAttributeType.FLOAT4,recordByteOffset=12))
                if(atlas!=null) b.streamAttribute(RawMeshStreamAttribute(
                    MeshVertexAttribute.UV0,MeshVertexAttributeType.FLOAT2,recordByteOffset=28))
                b.vertexCount(page.vertices).indexCount(indexCount).isDynamic(true)
                    .indexType(MeshIndexSizeType.UNSIGNED_SHORT)
                    .boundingBox(BoundingBox(V.ZERO,V(24f)))
                    .addSubMesh(0,indexCount,0,name,PrimitiveType.TRIANGLES).build()
            }
            mesh = descriptor.use { d ->
                RawMesh.create(d).use { raw ->
                    check(raw.populateVertexBuffer(0,writer))
                    check(raw.populateIndicesBuffer { it.asShortBuffer().put(indices); true })
                    MeshResource.createWithRawMesh(raw,name)
                }
            }
            node = root.child(ModelEntity(mesh,material))
            node.setName(name)
            node.enabled = false
        }

        fun update(vertices: Int) {
            val needed = page.active(vertices)
            if (needed) {
                if (!mesh.updateRawMeshVertexBuffer(0,writer)) return
                if (BuildConfig.BENCH) sent += length*4
            }
            if (needed!=visible) {
                node.enabled = needed
                visible = needed
            }
        }
    }
    private val surfaces = Array(pages.size) { i -> Surface(root,pages[i],atlas,if (i==0) name else "$name $i") }

    fun texel(x: Float,y: Float,z: Float,u: Float,v: Float) {
        val start = count++*stride
        data[start] = x
        data[start+1] = y
        data[start+2] = z
        data.fill(1f,start+3,start+7)
        data[start+7] = u
        data[start+8] = v
    }

    fun vertex(x: Float,y: Float,z: Float,r: Float,g: Float,b: Float,a: Float): Int {
        val j = count*7
        data[j] = x
        data[j+1] = y
        data[j+2] = z
        data[j+3] = r
        data[j+4] = g
        data[j+5] = b
        data[j+6] = a
        return count++
    }

    fun vertex(p: V,rgb: Int,l: Float=1f) = vertex(p.x,p.y,p.z,rgb,l)

    fun vertex(x: Float,y: Float,z: Float,rgb: Int,l: Float=1f): Int {
        val r = (rgb shr 16)/255f
        val g = (rgb shr 8 and 255)/255f
        val b = (rgb and 255)/255f
        return vertex(x,y,z,r*r*l,g*g*l,b*b*l,1f)
    }

    private fun copy(i: Int) {
        System.arraycopy(data,i*7,upload,used,7)
        used += 7
    }

    fun triangle(a: Int,b: Int,c: Int) {
        copy(a)
        copy(b)
        copy(c)
    }

    fun quad(a: Int,b: Int,c: Int,d: Int) {
        triangle(a,b,c)
        triangle(c,d,a)
    }

    fun submit() {
        if (upload===data) used = count*stride
        pages.finish(upload,used)
        for (surface in surfaces) surface.update(used/stride)
        used = 0
        count = 0
    }
}
