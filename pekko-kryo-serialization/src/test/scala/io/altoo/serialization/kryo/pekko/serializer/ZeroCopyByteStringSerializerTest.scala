package io.altoo.serialization.kryo.pekko.serializer

import com.esotericsoftware.kryo.kryo5.Kryo
import com.esotericsoftware.kryo.kryo5.KryoException
import com.esotericsoftware.kryo.kryo5.io.{ByteBufferInput, Input, Output}
import org.apache.pekko.util.ByteString
import org.scalatest.flatspec.AnyFlatSpecLike
import org.scalatest.matchers.should.Matchers

class ZeroCopyByteStringSerializerTest extends AnyFlatSpecLike with Matchers {

  private val serializer = new ZeroCopyByteStringSerializer()

  behavior of "ZeroCopyByteStringSerializer"

  it should "round-trip a ByteString" in {
    val value = ByteString("foo")
    val output = new Output(64)
    serializer.write(new Kryo(), output, value)
    val input = new Input(output.toBytes)
    serializer.read(new Kryo(), input, classOf[ByteString]) shouldBe value
  }

  it should "read consecutive ByteStrings from one stream" in {
    val first = ByteString("foo")
    val second = ByteString("barbar")
    val output = new Output(64)
    serializer.write(new Kryo(), output, first)
    serializer.write(new Kryo(), output, second)
    val input = new Input(output.toBytes)
    serializer.read(new Kryo(), input, classOf[ByteString]) shouldBe first
    serializer.read(new Kryo(), input, classOf[ByteString]) shouldBe second
  }

  it should "reject a ByteString with an oversized declared length" in {
    val output = new Output(64)
    output.writeInt(Int.MaxValue, true)
    output.writeBytes(Array.fill(8)(0.toByte))
    val input = new Input(output.toBytes)
    an[KryoException] should be thrownBy {
      serializer.read(new Kryo(), input, classOf[ByteString])
    }
  }

  it should "fall back to the copying path for ByteBufferInput" in {
    val value = ByteString("foo")
    val output = new Output(64)
    serializer.write(new Kryo(), output, value)
    val input = new ByteBufferInput(output.toBytes)
    serializer.read(new Kryo(), input, classOf[ByteString]) shouldBe value
  }
}