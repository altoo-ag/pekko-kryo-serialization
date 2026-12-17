package io.altoo.serialization.kryo.pekko.serializer

import io.altoo.serialization.kryo.pekko.testkit.AbstractPekkoTest
import io.altoo.serialization.kryo.scala.serializer.ScalaKryo
import org.apache.pekko.actor.ActorRef
import org.apache.pekko.serialization.SerializationExtension
import org.apache.pekko.stream.scaladsl.{Keep, Sink, Source, StreamRefs}
import org.apache.pekko.stream.{Materializer, SinkRef, SourceRef, SystemMaterializer}
import com.typesafe.config.ConfigFactory

import _root_.scala.concurrent.duration.*
import _root_.scala.concurrent.Await

object StreamRefSerializerTest {
  private val testConfig =
    """
      |pekko {
      |  actor {
      |    serializers {
      |      kryo = "io.altoo.serialization.kryo.pekko.PekkoKryoSerializer"
      |    }
      |    serialization-bindings {
      |      "org.apache.pekko.stream.SinkRef" = kryo
      |      "org.apache.pekko.stream.SourceRef" = kryo
      |    }
      |  }
      |}
      |pekko-kryo-serialization {
      |  trace = true
      |  id-strategy = "default"
      |  implicit-registration-logging = true
      |  post-serialization-transformations = off
      |  kryo-initializer = "io.altoo.serialization.kryo.pekko.serializer.TestKryoInitializer"
      |}
      |""".stripMargin

  // impl classes are private[stream] - resolvable reflectively only
  def partnerRef(streamRef: AnyRef): ActorRef = {
    val field = streamRef.getClass.getDeclaredField("initialPartnerRef")
    field.setAccessible(true)
    field.get(streamRef).asInstanceOf[ActorRef]
  }
}

class TestKryoInitializer extends io.altoo.serialization.kryo.pekko.DefaultKryoInitializer {
  override def postInit(kryo: ScalaKryo): Unit = {
    super.postInit(kryo)
    initPekkoStreamSerializer(kryo)
  }
}

class StreamRefSerializerTest extends AbstractPekkoTest(ConfigFactory.parseString(StreamRefSerializerTest.testConfig)) {
  private val serialization = SerializationExtension(system)
  private implicit val materializer: Materializer = SystemMaterializer(system).materializer

  behavior of "StreamRefSerializer"

  it should "serialize and deserialize a SourceRef that can then be materialized" in {
    val sourceRef: SourceRef[Int] = Source(1 to 3).runWith(StreamRefs.sourceRef[Int]())

    val serialized = serialization.serialize(sourceRef)
    serialized shouldBe a[util.Success[?]]

    val deserialized = serialization.deserialize(serialized.get, classOf[SourceRef[Int]])
    deserialized shouldBe a[util.Success[?]]
    StreamRefSerializerTest.partnerRef(deserialized.get) shouldBe StreamRefSerializerTest.partnerRef(sourceRef)

    val received = Await.result(deserialized.get.source.runWith(Sink.seq[Int]), 10.seconds)
    received should contain theSameElementsInOrderAs (1 to 3)
  }

  it should "serialize and deserialize a SinkRef that can then be materialized" in {
    val (sinkRef, receivedFuture) = StreamRefs.sinkRef[Int]().toMat(Sink.seq[Int])(Keep.both).run()

    val serialized = serialization.serialize(sinkRef)
    serialized shouldBe a[util.Success[?]]

    val deserialized = serialization.deserialize(serialized.get, classOf[SinkRef[Int]])
    deserialized shouldBe a[util.Success[?]]
    StreamRefSerializerTest.partnerRef(deserialized.get) shouldBe StreamRefSerializerTest.partnerRef(sinkRef)

    Source(1 to 3).runWith(deserialized.get.sink())
    val received = Await.result(receivedFuture, 10.seconds)
    received should contain theSameElementsInOrderAs (1 to 3)
  }
}
