# Speech-to-Text Audio Quality Debugging Guide

## Overview
The app has been enhanced with comprehensive debugging functionality to help identify whether STT quality issues are due to:
1. Poor audio quality from the source
2. Audio degradation during processing
3. API-side issues

## What's Been Added

### 1. Audio File Saving
The app now automatically saves audio files at different stages:
- **extracted_audio_[timestamp].wav** - Original processed audio after conversion to 16kHz
- **pre_api_audio_[timestamp].wav** - Audio data just before sending to API

### 2. API Request/Response Logging
- **api_request_[timestamp].json** - Complete JSON payload sent to Baidu API
- **api_response_[timestamp].json** - API response including error details

### 3. Audio Quality Analysis
Automatic analysis of:
- RMS (Root Mean Square) levels for volume assessment
- Maximum amplitude detection
- Silence percentage calculation
- Duration estimation
- Quality warnings for common issues

### 4. File Locations
All debug files are saved to:
- **Cache Directory**: `/data/data/com.example.myapplication/cache/`
- **Downloads Folder**: `/storage/emulated/0/Download/` (for easy access)

## How to Use

### Step 1: Enable Logging
1. Connect your device via USB
2. Enable USB Debugging in Developer Options
3. Run: `adb logcat -s SpeechToTextService`

### Step 2: Trigger STT
1. Use the app's speech-to-text feature
2. Watch the logs for debug output

### Step 3: Analyze Debug Files
1. Check your device's Downloads folder
2. Look for files with timestamps matching your test
3. Compare audio files:
   - Play `extracted_audio_*.wav` to hear processed audio
   - Play `pre_api_*.wav` to verify no degradation occurred

### Step 4: Check API Communication
1. Open `api_request_*.json` to see what was sent
2. Open `api_response_*.json` to see API response
3. Look for error codes or unexpected responses

## Log Output Examples

### Successful Recognition
```
I/SpeechToTextService: ✅ Audio file saved to Downloads: /storage/emulated/0/Download/extracted_audio_1234567890.wav
I/SpeechToTextService: 🔊 Audio Quality Analysis:
I/SpeechToTextService:    📊 RMS Level: 1234.56 (higher = louder)
I/SpeechToTextService:    📈 Max Amplitude: 15000 / 32767 (45.8%)
I/SpeechToTextService:    🔇 Silence: 12.3% of samples
I/SpeechToTextService:    📏 Duration: ~3.2 seconds
I/SpeechToTextService: ✅ Audio quality appears acceptable
I/SpeechToTextService: 🔍 DEBUG FILES SUMMARY:
I/SpeechToTextService:    📁 Check Downloads folder for:
I/SpeechToTextService:    🎵 extracted_audio_1234567890.wav - Original processed audio
I/SpeechToTextService:    📄 api_request_1234567890.json - API request payload
```

### Quality Issues
```
I/SpeechToTextService: ⚠️ Audio seems very quiet - may affect recognition quality
I/SpeechToTextService: ⚠️ Audio contains mostly silence - may affect recognition
```

## Troubleshooting Common Issues

### Issue: No audio files in Downloads
**Cause**: Missing storage permissions
**Solution**: Grant storage permissions in app settings

### Issue: Audio files are silent
**Cause**: Audio capture or processing issue
**Solution**: Check microphone permissions and audio source

### Issue: API returns errors
**Cause**: Network, authentication, or audio format issues
**Solution**: Check `api_response_*.json` for specific error codes

### Issue: Good audio but poor recognition
**Cause**: API-side processing issues
**Solution**: Try different audio samples, check API documentation

## File Cleanup
Debug files accumulate over time. Periodically clean:
- App cache: Settings > Apps > MyApplication > Storage > Clear Cache
- Downloads folder: Manually delete debug files

## Next Steps
1. Test with known good audio samples
2. Compare recognition results with different audio qualities
3. Document patterns in API responses
4. Consider alternative STT providers if issues persist