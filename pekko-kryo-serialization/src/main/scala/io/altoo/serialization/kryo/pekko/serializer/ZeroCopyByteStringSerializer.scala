/**
  * *****************************************************************************
  * Copyright 2012 Roman Levenstein
  *
  * Licensed under the Apache License, Version 2.0 (the "License");
  * you may not use this file except in compliance with the License.
  * You may obtain a copy of the License at
  *
  *   http://www.apache.org/licenses/LICENSE-2.0
  *
  * Unless required by applicable law or agreed to in writing, software
  * distributed under the License is distributed on an "AS IS" BASIS,
  * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
  * See the License for the specific language governing permissions and
  * limitations under the License.
  * ****************************************************************************
  */

package io.altoo.serialization.kryo.pekko.serializer

import com.esotericsoftware.kryo.kryo5.io.{ByteBufferInput, Input}
import com.esotericsoftware.kryo.kryo5.Kryo
import org.apache.pekko.util.ByteString

/**
  * Opt-in zero-copy variant of [[ByteStringSerializer]]: the read path wraps Kryo's internal
  * input buffer instead of allocating and copying a new byte[] per ByteString.
  *
  * The returned ByteString shares memory with the input's byte[] - the caller must not modify
  * that array after deserialization. Only buffer-backed Kryo inputs qualify; ByteBufferInput
  * (no byte[] exposed) and stream-backed inputs fall back to the copying path.
  *
  * Note that Pekko's Artery remoting deserializes through ByteBufferSerializer/ByteBufferInput,
  * so it always takes the copying path here. The zero-copy gain applies to byte[]-based
  * deserialization (e.g. classic remoting, persistence, direct Serialization.deserialize calls).
  *
  * Not registered by default. To opt in, register it in a custom kryo initializer's `preInit`,
  * e.g. `kryo.addDefaultSerializer(classOf[ByteString], classOf[ZeroCopyByteStringSerializer])`.
  * Kryo picks the first matching default serializer, so registering after
  * DefaultKryoInitializer has registered ByteStringSerializer would be shadowed by it.
  */
class ZeroCopyByteStringSerializer extends ByteStringSerializer {

  override def read(kryo: Kryo, input: Input, typ: Class[? <: ByteString]): ByteString = {
    input match {
      case _: ByteBufferInput           => super.read(kryo, input, typ)
      case _ if input.getInputStream != null => super.read(kryo, input, typ)
      case _                            =>
        val len = input.readInt(true)
        // keep the Kryo 5.7 hostile-size validation that Input.readBytes would otherwise perform
        input.validateArrayLength(len)
        val buffer = input.getBuffer
        val position = input.position()
        input.setPosition(position + len)
        ByteString.fromArrayUnsafe(buffer, position, len)
    }
  }
}