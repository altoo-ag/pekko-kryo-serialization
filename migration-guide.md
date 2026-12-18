pekko-kryo-serialization - migration guide
=========================================


Migration to 1.6.0
------------------
* Kryo upgraded 5.6.2 -> 5.7.1 (via scala-kryo-serialization 1.6.0). The wire format stays compatible within the Kryo major version, but roll all remoting nodes together to be safe.
* New `max-decompressed-size` setting (default 16 MB) guards `lz4`/`deflate` decompression against oversized/hostile payloads. It is inherited automatically; raise it (or set `infinite`) only if compressed messages may decompress beyond 16 MB.
* Kryo 5.7 serializers for `Collections.unmodifiable*` / `Collections.synchronized*` wrappers are registered out of the box for the `default`, `incremental` and `automatic` id-strategies. With `id-strategy = "explicit"` register them in a custom initializer's `postInit` via `UnmodifiableCollectionSerializers.register(kryo)` / `SynchronizedCollectionSerializers.register(kryo)`.
* `infinite` (or `inf`) is now accepted for `max-buffer-size` / `max-decompressed-size` to express "no limit".
* Pekko 2 added a one-time `materialized` flag to pekko-stream stream ref impl classes, which kryo cannot serialize out of the box. If you send `SourceRef`/`SinkRef` to remote nodes, register `StreamRefSerializer` by calling `initPekkoStreamSerializer(kryo)` from `postInit` in a custom initializer - see the "How to serialize pekko-stream stream refs" section in the README.

Migration to 1.5.0
------------------
* Support for Scala 2.12 and JDK 11 has been dropped.
* Minimum requirements are now Scala 2.13.18 or 3.3.7 and JDK 17.

Migration from akka-kryo-serialization to pekko-kryo-serialization
-----------------------------
* You should upgrade to akka-kryo-serialization 2.5.0 before migrating to pekko-kryo-serialization and perform the respective [migrations](https://github.com/altoo-ag/akka-kryo-serialization/blob/master/migration-guide.md).
* To support efforts for live migration from Akka to Pekko, compat modules are available in both Akka and Pekko Kryo Serialization to help with wire compatibility of custom messages containing ActorRefs and ByteStrings.
  ```
  # on Pekko
  libraryDependencies += "io.altoo" %% "pekko-kryo-serialization-akka-compat" % "1.0.1"
  
  # on Akka
  libraryDependencies += "io.altoo" %% "pekko-kryo-serialization-akka-compat" % "2.5.2"
  ```
  Then configure (or derive from if using a custom initializer) `AkkaCompatKryoInitializer` (or `TypedAkkaCompatKryoInitializer` for pekko-typed) on Pekko, and `PekkoCompatKryoInitializer` on Akka.
  ```
  # on Pekko
  pekko-kryo-serialization.kryo-initializer = "io.altoo.pekko.serialization.kryo.compat.AkkaCompatKryoInitializer"
  
  # on Akka
  akka-kryo-serialization.kryo-initializer = "io.altoo.akka.serialization.kryo.compat.PekkoCompatKryoInitializer"
  ```
