package io.altoo.serialization.kryo.pekko.serializer

import org.apache.pekko.actor.ActorRef
import com.esotericsoftware.kryo.kryo5.io.{Input, Output}
import com.esotericsoftware.kryo.kryo5.{Kryo, Serializer}

import java.lang.reflect.Constructor
import java.lang.reflect.Field

/**
 * Serializer for pekko-stream stream refs (`org.apache.pekko.stream.impl.streamref.SourceRefImpl`
 * and `SinkRefImpl`), which are wrappers around their initial partner `ActorRef`.
 *
 * Pekko 2.0 added a `materialized: AtomicBoolean` field guarding one-time materialization of the ref.
 * It is local runtime state - not part of equality or the product representation. The field is
 * therefore on purpose ignored.
 *
 * Deliberately has no compile-time dependency on pekko-stream - the easiest way to register it is
 * calling `initPekkoStreamSerializer` in a custom `DefaultKryoInitializer`:
 * {{{
 *   override def postInit(kryo: ScalaKryo): Unit = {
 *     super.postInit(kryo)
 *     initPekkoStreamSerializer(kryo)
 *   }
 * }}}
 */
class StreamRefSerializer(cls: Class[?], refSerializer: ActorRefSerializer) extends Serializer[AnyRef] {

  private val partnerRefField: Field = {
    val field = cls.getDeclaredField("initialPartnerRef")
    field.setAccessible(true)
    field
  }

  private val constructor: Constructor[?] = {
    val ctor = cls.getDeclaredConstructor(classOf[ActorRef])
    ctor.setAccessible(true)
    ctor
  }

  override def write(kryo: Kryo, output: Output, obj: AnyRef): Unit =
    refSerializer.write(kryo, output, partnerRefField.get(obj).asInstanceOf[ActorRef])

  override def read(kryo: Kryo, input: Input, typ: Class[? <: AnyRef]): AnyRef =
    constructor.newInstance(refSerializer.read(kryo, input, classOf[ActorRef])).asInstanceOf[AnyRef]
}
