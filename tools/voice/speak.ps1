# Speaks the lines of the automated defibrillator with the male voice that comes with Windows. sound_art.py gives it its loudspeaker.
# Run once after changing a line: powershell -File tools/voice/speak.ps1
Add-Type -AssemblyName System.Speech
$voice = New-Object System.Speech.Synthesis.SpeechSynthesizer
$voice.SelectVoiceByHints([System.Speech.Synthesis.VoiceGender]::Male)
$voice.Rate = 0
$lines = @{
    attach = 'Attach the pads to the bare chest.'
    analyzing = 'Analyzing. Do not touch the patient.'
    shockable = 'Shockable rhythm found. Shock advised.'
    not_shockable = 'This rhythm is not shockable.'
    charging = 'Charging.'
    clear = 'Stand clear.'
    press = 'Press the flashing button, now.'
    delivered = 'Shock delivered.'
    cpr = 'Check for a pulse. Begin compressions, if there is none.'
    check = 'The pads are in the wrong place. Move the pads, as shown on the screen.'
}
$format = New-Object System.Speech.AudioFormat.SpeechAudioFormatInfo(44100, [System.Speech.AudioFormat.AudioBitsPerSample]::Sixteen, [System.Speech.AudioFormat.AudioChannel]::Mono)
foreach ($name in $lines.Keys) {
    $voice.SetOutputToWaveFile((Join-Path $PSScriptRoot "$name.wav"), $format)
    $voice.Speak($lines[$name])
}
$voice.SetOutputToNull()
Write-Output $voice.Voice.Name
