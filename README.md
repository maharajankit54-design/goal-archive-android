# GOAL ARCHIVE
**Personal Discipline & Life Management**  
*Created for Personal Use — पं. अंकित शर्मा*

---

## मुख्य विशेषताएँ
- **ब्रांड व पहचान:** आधिकारिक नाम `GOAL ARCHIVE`, व्यक्तिगत पहचान `पं. अंकित शर्मा`, कस्टम लोगो, Adaptive Launcher Icon और Splash Screen।
- **VIP थीम सिस्टम:** `Royal Dark` (Midnight Navy + Charcoal + Champagne Gold), `Royal Light` (Warm Ivory + White + Muted Gold) और `System Default`।
- **ऑफ़लाइन भक्ति दृश्य:** श्री गणेश जी, भगवान शिव, श्री हनुमान जी, श्रीराम दरबार और श्रीकृष्ण जी की 5 मूल उच्च-गुणवत्ता वाली तस्वीरें ऐप संसाधनों में ऑफ़लाइन संलग्न हैं।
- **संपूर्ण अनुशासन मॉड्यूल:** बड़े जीवन लक्ष्य, नित्य नियम, पाठ पुस्तकालय (PDF/Image), अनुष्ठान/जाप ट्रैकर (6,00,000 संकल्प / कस्टम माला), 24-घंटे समय हिसाब, मासिक कैलेंडर/रिपोर्ट (CSV/PDF Export), WAL-safe ZIP बैकअप/रीस्टोर और Checksum-verified GitHub Releases अपडेटर।

## GitHub पर अपलोड और ऑटो APK बिल्ड
1. [github.com](https://github.com) पर नया Repository बनाएँ (जैसे `goal-archive-android`)।
2. `GoalArchive` फ़ोल्डर में चलाएँ:
   ```bash
   git init
   git add .
   git commit -m "Initial release: GOAL ARCHIVE v1.0.0"
   git branch -M main
   git remote add origin https://github.com/<YOUR_USERNAME>/goal-archive-android.git
   git push -u origin main
   ```
3. Push होते ही **GitHub Actions** (`android-release.yml`) स्वतः यूनिट टेस्ट, Lint और APK बिल्ड चलाएगा। Release पब्लिश करने के लिए `git tag v1.0.0 && git push origin v1.0.0` चलाएँ।

## Signing Key सुरक्षा
```bash
keytool -genkey -v -keystore goalarchive-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias goalarchive
```
> **महत्वपूर्ण:** यदि आप किसी पुराने पैकेज ID से माइग्रेट कर रहे हैं तो पहले पुराने ऐप से **Backup Now** द्वारा ZIP बैकअप लें और नए `com.goalarchive.app` में **Restore Backup** करें। Signing Key (`.jks`) को हमेशा सुरक्षित रखें।
