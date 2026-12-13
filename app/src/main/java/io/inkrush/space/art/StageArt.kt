package io.inkrush.space.art

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3 as V

val Entity.transform get() = components[TransformComponent::class.java]!!

fun Entity.place(p: V, size: Float = 1f, yaw: Float = 0f, roll: Float = 0f): Entity {
    transform.setPosition(p).setScaleVector(V(size)).setEulerAngles(EulerAngles(yaw=yaw,roll=roll))
    return this
}

fun Entity.child(e: Entity = Entity()): Entity {
    addChild(e)
    return e
}

fun pigment(rgb: Int = 0xffffff) = UnlitMaterial.create().apply {
    setApplyToneMapping(false)
    setBaseColor(color(rgb))
    setCullingMode(MaterialCullingMode.NONE)
}

fun Entity.sticker(texture: TextureResource, width: Float, height: Float): Entity {
    val print = UnlitMaterial.create(BlendingMode.MASKED).apply {
        setApplyToneMapping(false)
        setBaseColorTexture(texture)
        setOpacityThreshold(.45f)
    }
    return child(ModelEntity(MeshResource.createPlane(width,height),print))
}
