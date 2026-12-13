# Minecraft 26.4 schematic shaders

On Fabric with the OpenGL graphics backend, open **Ab's Tool → Optimization → Schematic shader compatibility** and select **AUTO**. Use `/abstool schematicshader status` to check the active backend and dependency versions.

| Litematica | MaLiLib | Iris | Sodium |
| --- | --- | --- | --- |
| [0.30.0](https://modrinth.com/mod/litematica/version/HY9kZb7x) | [0.31.0](https://modrinth.com/mod/malilib/version/gWgYWYFw) | [1.12.4](https://modrinth.com/mod/iris/version/ZPKMScvh) | [0.9.4](https://modrinth.com/mod/sodium/version/Q5eO2uNw) |

The adapter checks the installed renderer bytecode and Iris interface before applying its Mixins. It uses Litematica's draw records for both the simple and legacy renderers and composites the ghost blocks after Iris. The opacity multiplier remains in the same settings category.

To run the Fabric world fixture, put the dependency JARs in `build/reference/testmods` as `litematica.jar`, `malilib.jar`, `iris.jar`, and `sodium.jar`. Put the Complementary Reimagined shader pack there as `ComplementaryReimagined.zip`.

```powershell
.\gradlew.bat :fabric:runClientGameTest -PworldTests -PschematicTests -PwithIrisTest
```

The fixture uses a disposable world and the same GPU validation setting as a release client. This setting is part of the test mod.
