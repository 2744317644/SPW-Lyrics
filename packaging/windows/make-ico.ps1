# 生成 SPW Lyrics 应用图标（多尺寸 PNG 压缩 ICO）。
# 用法：powershell -ExecutionPolicy Bypass -File packaging\windows\make-ico.ps1
param(
    [string]$Output = (Join-Path $PSScriptRoot 'app.ico')
)

Add-Type -AssemblyName System.Drawing

function New-IconPng([int]$size) {
    $bmp = New-Object System.Drawing.Bitmap($size, $size, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $g.Clear([System.Drawing.Color]::Transparent)

    $pad = [float]($size * 0.06)
    $side = [float]($size - 2 * $pad)
    $radius = [float]($side * 0.24)
    $path = New-Object System.Drawing.Drawing2D.GraphicsPath
    $r2 = $radius * 2
    $path.AddArc($pad, $pad, $r2, $r2, 180, 90)
    $path.AddArc($pad + $side - $r2, $pad, $r2, $r2, 270, 90)
    $path.AddArc($pad + $side - $r2, $pad + $side - $r2, $r2, $r2, 0, 90)
    $path.AddArc($pad, $pad + $side - $r2, $r2, $r2, 90, 90)
    $path.CloseFigure()

    $brush = New-Object System.Drawing.Drawing2D.LinearGradientBrush(
        (New-Object System.Drawing.PointF($pad, $pad)),
        (New-Object System.Drawing.PointF(($pad + $side), ($pad + $side))),
        [System.Drawing.Color]::FromArgb(255, 59, 130, 246),
        [System.Drawing.Color]::FromArgb(255, 37, 99, 235))
    $g.FillPath($brush, $path)

    $white = [System.Drawing.Color]::FromArgb(255, 255, 255, 255)
    $pen = New-Object System.Drawing.Pen($white, [float]($size * 0.075))
    $pen.StartCap = [System.Drawing.Drawing2D.LineCap]::Round
    $pen.EndCap = [System.Drawing.Drawing2D.LineCap]::Round

    # 音符：两根符干 + 顶部横梁 + 两个符头
    $stemX1 = $size * 0.40
    $stemX2 = $size * 0.67
    $stemTop = $size * 0.30
    $stemBottom = $size * 0.66
    $g.DrawLine($pen, [float]$stemX1, [float]$stemTop, [float]$stemX1, [float]$stemBottom)
    $g.DrawLine($pen, [float]$stemX2, [float]($stemTop + $size * 0.05), [float]$stemX2, [float]($stemBottom - $size * 0.02))
    $g.DrawLine($pen, [float]$stemX1, [float]$stemTop, [float]$stemX2, [float]($stemTop + $size * 0.05))

    $headW = [float]($size * 0.17)
    $headH = [float]($size * 0.125)
    $noteBrush = New-Object System.Drawing.SolidBrush($white)
    $g.FillEllipse($noteBrush, [float]($stemX1 - $headW * 0.78), [float]($stemBottom - $headH * 0.35), $headW, $headH)
    $g.FillEllipse($noteBrush, [float]($stemX2 - $headW * 0.78), [float]($stemBottom - $size * 0.02 - $headH * 0.35), $headW, $headH)

    $ms = New-Object System.IO.MemoryStream
    $bmp.Save($ms, [System.Drawing.Imaging.ImageFormat]::Png)
    $bytes = $ms.ToArray()
    $ms.Dispose()
    $noteBrush.Dispose()
    $pen.Dispose()
    $brush.Dispose()
    $path.Dispose()
    $g.Dispose()
    $bmp.Dispose()
    return ,$bytes
}

$sizes = @(16, 24, 32, 48, 64, 128, 256)
$images = @()
foreach ($s in $sizes) { $images += ,(New-IconPng $s) }

$out = New-Object System.IO.MemoryStream
$writer = New-Object System.IO.BinaryWriter($out)
$writer.Write([uint16]0)          # reserved
$writer.Write([uint16]1)          # type: icon
$writer.Write([uint16]$sizes.Count)

$offset = 6 + 16 * $sizes.Count
for ($i = 0; $i -lt $sizes.Count; $i++) {
    $dim = $sizes[$i]
    $dimByte = 0
    if ($dim -lt 256) { $dimByte = $dim }
    $writer.Write([byte]$dimByte)
    $writer.Write([byte]$dimByte)
    $writer.Write([byte]0)        # palette
    $writer.Write([byte]0)        # reserved
    $writer.Write([uint16]1)      # planes
    $writer.Write([uint16]32)     # bit count
    $writer.Write([uint32]$images[$i].Length)
    $writer.Write([uint32]$offset)
    $offset += $images[$i].Length
}
foreach ($img in $images) { $writer.Write($img) }
$writer.Flush()
[System.IO.File]::WriteAllBytes($Output, $out.ToArray())
$writer.Dispose()
$out.Dispose()
Write-Output "icon written: $Output"
