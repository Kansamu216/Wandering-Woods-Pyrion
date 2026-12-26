[CmdletBinding()]
param(
    [switch]$CleanLegacy
)

Set-StrictMode -Version Latest
$projectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$packagePath = Join-Path $projectRoot 'audio/packages/Wandering-Woods-Pyrion-Audio-Release.zip'
$mapPath = Join-Path $projectRoot 'audio/design/mod-sound-map.json'
$soundsRoot = Join-Path $projectRoot 'src/main/resources/assets/pyrion/sounds'
$soundsJsonPath = Join-Path $projectRoot 'src/main/resources/assets/pyrion/sounds.json'
$javaPath = Join-Path $projectRoot 'src/main/java/dev/kansamu/pyrion/PyrionSounds.java'

foreach ($requiredPath in @($packagePath, $mapPath, $soundsRoot, $javaPath)) {
    if (-not (Test-Path -LiteralPath $requiredPath)) {
        throw "Required path is missing: $requiredPath"
    }
}

$map = Get-Content -LiteralPath $mapPath -Raw | ConvertFrom-Json
$oldSounds = if (Test-Path -LiteralPath $soundsJsonPath) {
    Get-Content -LiteralPath $soundsJsonPath -Raw | ConvertFrom-Json
} else {
    $null
}

$javaText = Get-Content -LiteralPath $javaPath -Raw
$registered = [regex]::Matches($javaText, 'static final DeferredHolder<SoundEvent, SoundEvent>\s+\w+\s*=\s*sound\("([^"]+)"\)') |
    ForEach-Object { $_.Groups[1].Value }
$mapped = @($map.events.PSObject.Properties | ForEach-Object { $_.Name })
$missing = @($registered | Where-Object { $_ -notin $mapped })
if ($missing.Count -gt 0) {
    throw "Audio map is missing registered sound events: $($missing -join ', ')"
}

Add-Type -AssemblyName System.IO.Compression.FileSystem
$archive = [System.IO.Compression.ZipFile]::OpenRead((Resolve-Path -LiteralPath $packagePath))
try {
    $written = @{}
    $soundDefinitions = [ordered]@{}
    $sourceCount = 0
    $outputCount = 0

    if ($CleanLegacy) {
        $resolvedSoundsRoot = (Resolve-Path -LiteralPath $soundsRoot).Path
        $expectedSoundsRoot = [System.IO.Path]::GetFullPath($soundsRoot)
        if ($resolvedSoundsRoot -ne $expectedSoundsRoot) {
            throw "Refusing to clean unexpected resource root: $resolvedSoundsRoot"
        }
        Get-ChildItem -LiteralPath $soundsRoot -Force | Where-Object { $_.Name -ne 'final' } | ForEach-Object {
            Remove-Item -LiteralPath $_.FullName -Recurse -Force
        }
    }

    $finalRoot = Join-Path $soundsRoot 'final'
    if (-not (Test-Path -LiteralPath $finalRoot)) {
        New-Item -ItemType Directory -Path $finalRoot -Force | Out-Null
    }

    foreach ($eventProperty in $map.events.PSObject.Properties) {
        $eventId = $eventProperty.Name
        $definition = $eventProperty.Value
        $sources = @($definition.sources)
        if ($sources.Count -eq 0) {
            throw "Event has no sources: $eventId"
        }

        $hasExplicitOutput = $definition.PSObject.Properties.Name -contains 'output'
        if ($hasExplicitOutput) {
            $outputs = @($definition.output)
            if ($outputs.Count -ne $sources.Count) {
                throw "Output count does not match source count for $eventId"
            }
        } else {
            $parts = $eventId.Split('.', 2)
            $category = $parts[0]
            $name = $parts[1]
            $outputs = @()
            for ($index = 0; $index -lt $sources.Count; $index++) {
                $suffix = if ($sources.Count -eq 1) { '' } else { "_$($index + 1)" }
                $outputs += "final/$category/$name$suffix.ogg"
            }
        }

        $soundNames = @()
        for ($index = 0; $index -lt $sources.Count; $index++) {
            $source = [string]$sources[$index]
            $outputRelative = ([string]$outputs[$index]).Replace('\', '/')
            if (-not $outputRelative.StartsWith('final/', [System.StringComparison]::Ordinal) -or $outputRelative.Contains('..')) {
                throw "Audio output must stay under final/: $outputRelative"
            }
            if (-not $outputRelative.EndsWith('.ogg', [System.StringComparison]::OrdinalIgnoreCase)) {
                throw "Audio output must be an OGG file: $outputRelative"
            }

            $entry = $archive.GetEntry($source)
            if ($null -eq $entry) {
                throw "Audio source is missing from the release package: $source"
            }
            $sourceCount++

            $destination = Join-Path $soundsRoot ($outputRelative.Replace('/', [System.IO.Path]::DirectorySeparatorChar))
            $destinationDirectory = Split-Path -Parent $destination
            if (-not (Test-Path -LiteralPath $destinationDirectory)) {
                New-Item -ItemType Directory -Path $destinationDirectory -Force | Out-Null
            }

            if ($written.ContainsKey($outputRelative)) {
                if ($written[$outputRelative] -ne $source) {
                    throw "Two different sources target the same output: $outputRelative"
                }
            } else {
                $inputStream = $entry.Open()
                try {
                    $outputStream = [System.IO.File]::Create($destination)
                    try {
                        $inputStream.CopyTo($outputStream)
                    } finally {
                        $outputStream.Dispose()
                    }
                } finally {
                    $inputStream.Dispose()
                }
                $written[$outputRelative] = $source
                $outputCount++
            }

            $soundName = $outputRelative.Substring(0, $outputRelative.Length - 4)
            $soundNames += "pyrion:$soundName"
        }

        $eventDefinition = [ordered]@{}
        $oldProperty = if ($null -ne $oldSounds) { $oldSounds.PSObject.Properties[$eventId] } else { $null }
        if ($null -ne $oldProperty -and $oldProperty.Value.PSObject.Properties.Name -contains 'subtitle') {
            $eventDefinition['subtitle'] = $oldProperty.Value.subtitle
        }
        $soundValues = @()
        $isStream = ($definition.PSObject.Properties.Name -contains 'stream') -and [bool]$definition.stream
        foreach ($soundName in $soundNames) {
            if ($isStream) {
                $soundValues += [ordered]@{ name = $soundName; stream = $true }
            } else {
                $soundValues += $soundName
            }
        }
        $eventDefinition['sounds'] = $soundValues
        $soundDefinitions[$eventId] = $eventDefinition
    }

    $json = $soundDefinitions | ConvertTo-Json -Depth 20
    $utf8NoBom = [System.Text.UTF8Encoding]::new($false)
    [System.IO.File]::WriteAllText($soundsJsonPath, $json + [Environment]::NewLine, $utf8NoBom)

    [pscustomobject]@{
        Events = $soundDefinitions.Count
        SourceEntries = $sourceCount
        UniqueResources = $outputCount
        ResourceRoot = $finalRoot
        SoundsJson = $soundsJsonPath
    } | Format-List
} finally {
    $archive.Dispose()
}
