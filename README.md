# File Manager Pro — APK বিল্ড নির্দেশিকা (GitHub Actions)

এই প্রোজেক্টটি কোনো Android Studio ছাড়াই সরাসরি **GitHub Actions** ব্যবহার করে স্বয়ংক্রিয়ভাবে ইনস্টলযোগ্য **Debug APK** (`app-debug.apk`) তৈরি করতে প্রস্তুত।

## কীভাবে APK তৈরি ও ডাউনলোড করবেন

1. **GitHub-এ কোড পুশ করুন:** AI Studio-র GitHub প্যানেল থেকে আপনার রিপোজিটরিতে (`yasminsoniya7-dot/File-Manager-Pro-App-`) সর্বশেষ কোড পুশ করুন।
2. **Actions ট্যাবে যান:** GitHub-এ আপনার রিপোজিটরি খুলে উপরের **Actions** ট্যাবে ক্লিক করুন।
3. **বিল্ড চালু করুন:** কোড `main` বা `master` ব্রাঞ্চে পুশ হলেই **Build Debug APK** ওয়ার্কফ্লো নিজে থেকেই চালু হবে। চাইলে বাম পাশে **Build Debug APK** নির্বাচন করে **Run workflow** বাটনে ক্লিক করে ম্যানুয়ালিও চালাতে পারবেন।
4. **APK ডাউনলোড করুন:** বিল্ড শেষ হলে সবুজ টিক চিহ্ন (`✓`) দেখাবে। ওই রানে ক্লিক করে নিচের **Artifacts** অংশ থেকে **`FileManagerPro-Debug-APK`** ডাউনলোড করুন।
5. **ফোনে ইনস্টল করুন:** ডাউনলোড করা ZIP ফাইলটি আনজিপ করলে ভেতরে **`app-debug.apk`** পাবেন। ফোনে ট্যাপ করে ইনস্টল করুন (প্রয়োজনে "Install unknown apps" অনুমতি চালু করুন)। আগে ফোনে পুরোনো কোনো `FileMaster Pro` ইনস্টল থাকলে সেটি **Uninstall** করে নতুনটি ইনস্টল করুন।

## ওয়ার্কফ্লোতে যা যা স্বয়ংক্রিয়ভাবে সামলানো হয়

- **JDK 17 ও Gradle 9.3.1:** AGP 9.1.1-এর উপযোগী JDK 17 এবং Gradle ক্যাশিং সেটআপ।
- **Android SDK API 37:** লাইসেন্স গ্রহণ করে `platforms;android-37.0` ইনস্টল (প্রয়োজনে Gradle ফলব্যাক)।
- **Keystore সমাধান:** `.gitignore`-এর কারণে `debug.keystore` না থাকলেও `debug.keystore.base64` থেকে ডিকোড করে নেয়; সেটি না থাকলে স্ট্যান্ডার্ড `keytool` দিয়ে তৈরি করে।
- **Gradle Wrapper ফলব্যাক:** `gradle-wrapper.jar` মিসিং থাকলে স্বয়ংক্রিয়ভাবে Gradle 9.3.1 সেটআপ করে বিল্ড সম্পন্ন করে।
