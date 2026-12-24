./gradlew --no-daemon compileJava > c.log 2>&1
mkdir -p shots; CP=$(find . $HOME/.gradle -name '*.jar' \( -name 'minecraft-merged*' -o -name 'minecraft-client*' -o -name 'minecraft-common*' \) ! -name '*sources*' | tr '\n' ':')
echo > shots/compile.txt
{ javap -cp "$CP" com.mojang.blaze3d.vertex.PoseStack; J=$(find . $HOME/.gradle -name 'joml*.jar' | head -1); echo $J; javap -cp "$CP" com.mojang.math.Axis; } > shots/api.txt 2>&1
