param(
    [Parameter(Mandatory)] [string] $Artifact,
    [Parameter(Mandatory)] [string] $Angelica,
    [Parameter(Mandatory)] [string] $MinecraftSrg
)
$ErrorActionPreference = 'Stop'
function Inspect([string] $Jar, [string] $Type, [string[]] $Needles, [string] $Release = '8') {
    $text = (& javap --multi-release $Release -classpath $Jar -p -c -s $Type) -join "`n"
    if ($LASTEXITCODE -ne 0) { throw "javap failed on $Type" }
    foreach ($needle in $Needles) {
        if (!$text.Contains($needle)) { throw "Hook contract changed in ${Type}: $needle" }
    }
    $text
}
function Assert-Call([string] $Bytecode, [string] $Name, [string] $Descriptor, [string] $Invocation) {
    $pattern = '(?ms)^  [^ \r\n][^\r\n]*?\b' + [regex]::Escape($Name) + '\([^\r\n]*\);\n    descriptor: ' + [regex]::Escape($Descriptor) + '\n.*?(?=^  \S|^}|\z)'
    $method = [regex]::Match($Bytecode, $pattern)
    if (!$method.Success -or [regex]::Matches($method.Value, [regex]::Escape($Invocation)).Count -ne 1) {
        throw "Expected exactly one ${Invocation} call in $Name$Descriptor"
    }
}
$package = 'com.gtnewhorizons.angelica.rendering.celeritas'
$execute = '(Lorg/embeddedt/embeddium/impl/render/chunk/compile/ChunkBuildContext;Lorg/embeddedt/embeddium/impl/util/task/CancellationToken;)Lorg/embeddedt/embeddium/impl/render/chunk/compile/ChunkBuildOutput;'
$blockRead = 'IBlockAccess.func_147439_a:(III)Lnet/minecraft/block/Block;'
foreach ($release in '8','17','21') {
    $mesher = Inspect $Angelica "$package.AngelicaChunkBuilderMeshingTask" @(
        'getBlockAccess:()Lnet/minecraft/world/IBlockAccess;',
        'captureDeferred(', 'finishDeferred(', 'DeferredSectionMesh.slice:L') $release
    Assert-Call $mesher 'execute' $execute $blockRead
    Assert-Call $mesher 'prescanDeferred' '(Lnet/minecraft/world/IBlockAccess;III[J)Z' $blockRead
    Assert-Call $mesher 'execute' $execute 'SectionVisibilityBuilder.computeVisibilityEncoding:()J'
    Assert-Call $mesher 'drawBlock' '(Lnet/minecraft/block/Block;IIIILnet/minecraft/client/renderer/Tessellator;Lnet/minecraft/client/renderer/RenderBlocks;)V' 'RenderBlocks.func_147805_b:(Lnet/minecraft/block/Block;III)Z'
    $null = Inspect $Angelica "$package.world.WorldSlice" @('func_147439_a(int, int, int)', 'func_72802_i(int, int, int, int)', 'getRawSkyLight(int, int, int)', 'getLightLevel(net.minecraft.world.EnumSkyBlock, int, int, int)') $release
    $null = Inspect $Angelica "$package.AngelicaMainThreadMeshingTask" @('void initBlockAccess()', 'net/minecraft/world/ChunkCache."<init>":(Lnet/minecraft/world/World;IIIIIII)V') $release
    $null = Inspect $Angelica "$package.threading.ThreadedAngelicaChunkBuilderMeshingTask" @('WorldSlice.copyData:', 'AngelicaChunkBuilderMeshingTask.execute:') $release
    $null = Inspect $Angelica 'com.gtnewhorizons.angelica.client.rendering.AngelicaFogService' @('ChunkFogMode getFogMode()', 'float getFogCutoff()') $release
    $null = Inspect $Angelica 'net.coderbot.iris.uniforms.CommonUniforms' @('static float getNightVision()') $release
    $null = Inspect $Angelica 'net.irisshaders.iris.api.v0.IrisApi' @('boolean isShaderPackInUse()') $release
}
$null = Inspect $MinecraftSrg 'net.minecraft.world.ChunkCache' @('func_147439_a(int, int, int)', 'func_72802_i(int, int, int, int)', 'func_72812_b(net.minecraft.world.EnumSkyBlock, int, int, int)')
$null = Inspect $MinecraftSrg 'net.minecraft.client.renderer.RenderGlobal' @('void func_72712_a()')
$renderBlocks = Inspect $MinecraftSrg 'net.minecraft.client.renderer.RenderBlocks' @('boolean field_147837_f;')
Assert-Call $renderBlocks 'func_147753_b' '(Z)V' 'Field field_147837_f:Z'
$null = Inspect $MinecraftSrg 'net.minecraft.client.renderer.EntityRenderer' @('DynamicTexture field_78513_d;', 'boolean field_78536_aa;')
$dynamicTexture = Inspect $MinecraftSrg 'net.minecraft.client.renderer.texture.DynamicTexture' @('void func_110564_a()')
Assert-Call $dynamicTexture 'func_110564_a' '()V' 'TextureUtil.func_110988_a:(I[III)V'

Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [IO.Compression.ZipFile]::OpenRead($Artifact)
try {
    foreach ($required in 'META-INF/MANIFEST.MF','LICENSE','mcmod.info','grayxray-logo.png','mixins.grayxray.json','gray/Core.class','gray/GRay.class','gray/mixin/MeshingTaskMixin.class','gray/mixin/WorldSliceMixin.class','gray/mixin/MainThreadTaskMixin.class','gray/mixin/TerrainFogMixin.class','gray/mixin/RenderBlocksAccess.class','gray/mixin/EntityRendererAccess.class','gray/mixin/DynamicTextureMixin.class','gray/mixin/ShaderNightVisionMixin.class','gray/RenderMask$CaveAccess.class','assets/grayxray/lang/en_US.lang','assets/grayxray/lang/zh_CN.lang') {
        if ($null -eq $zip.GetEntry($required)) { throw "Missing artifact entry: $required" }
    }
    $reader = [IO.StreamReader]::new($zip.GetEntry('META-INF/MANIFEST.MF').Open())
    try { if ($reader.ReadToEnd() -notmatch '(?m)^FMLCorePlugin: gray\.Core\r?$') { throw 'Wrong manifest bootstrap class' } }
    finally { $reader.Dispose() }
    foreach ($entry in $zip.Entries) {
        if ($entry.Name -eq '' -or $entry.FullName -match '^(?:META-INF/MANIFEST\.MF|LICENSE|mcmod\.info|grayxray-logo\.png|mixins\.grayxray\.json|assets/grayxray/lang/(?:en_US|zh_CN)\.lang)$') { continue }
        if ($entry.FullName -notmatch '^gray/(?:[\w$]+/)*[\w$]+\.class$') { throw "Unexpected artifact entry: $($entry.FullName)" }
        $stream = [IO.BinaryReader]::new($entry.Open())
        try { $header = $stream.ReadBytes(8) }
        finally { $stream.Dispose() }
        if ([BitConverter]::ToString($header) -ne 'CA-FE-BA-BE-00-00-00-34') { throw "Not Java 8 bytecode: $($entry.FullName)" }
    }
} finally { $zip.Dispose() }
Write-Host 'Verified artifact contents and base / Java 17 / Java 21 Celeritas hook signatures and call sites.'
