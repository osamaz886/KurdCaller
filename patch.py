import os
icons = {
    'ic_mic_off': 'M9 5a3 3 0 0 1 6 0v6a3 3 0 0 1-6 0zM5 11a7 7 0 0 0 14 0M12 18v3M4 4l16 16',
    'ic_speaker': 'M4 9h4l5-4v14l-5-4H4zM16 9a4 4 0 0 1 0 6M18.5 6.5a8 8 0 0 1 0 11',
    'ic_pause': 'M9 5v14M15 5v14',
    'ic_keys': 'M6 5h.01M12 5h.01M18 5h.01M6 11h.01M12 11h.01M18 11h.01M6 17h.01M12 17h.01M18 17h.01',
    'ic_call': 'M5 4h4l2 5-2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2A15 15 0 0 1 3 6a2 2 0 0 1 2-2z',
}
os.makedirs('android/app/src/main/res/drawable', exist_ok=True)
for name, d in icons.items():
    with open('android/app/src/main/res/drawable/%s.xml' % name, 'w') as f:
        f.write('<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="28dp" android:height="28dp" '
                'android:viewportWidth="24" android:viewportHeight="24"><path android:pathData="%s" android:strokeColor="#FFFFFF" '
                'android:strokeWidth="%s" android:strokeLineCap="round" android:strokeLineJoin="round"/></vector>'
                % (d, '2.8' if name == 'ic_keys' else '1.9'))

p = 'android/app/src/main/AndroidManifest.xml'
s = open(p, encoding='utf-8').read()

def perm(n):
    return '<uses-permission android:name="android.permission.%s"/>' % n

dial = ''.join(
    '<intent-filter><action android:name="android.intent.action.%s"/>'
    '<category android:name="android.intent.category.DEFAULT"/>%s</intent-filter>' % (a, d)
    for a, d in [('DIAL', ''), ('DIAL', '<data android:scheme="tel"/>'), ('VIEW', '<data android:scheme="tel"/>')])
s = s.replace('</activity>', dial + '</activity>', 1)

extra = '''<activity android:name=".CallActivity" android:exported="false" android:launchMode="singleInstance"
    android:excludeFromRecents="true" android:theme="@android:style/Theme.Material.NoActionBar"/>
<service android:name=".CallService" android:exported="true" android:permission="android.permission.BIND_INCALL_SERVICE">
    <meta-data android:name="android.telecom.IN_CALL_SERVICE_UI" android:value="true"/>
    <intent-filter><action android:name="android.telecom.InCallService"/></intent-filter>
</service>
</application>'''
s = s.replace('</application>', extra)
names = ['READ_CONTACTS', 'WRITE_CONTACTS', 'CALL_PHONE', 'USE_FULL_SCREEN_INTENT', 'POST_NOTIFICATIONS', 'WAKE_LOCK', 'READ_SMS', 'VIBRATE', 'READ_CALL_LOG', 'WRITE_SETTINGS']
s = s.replace('</manifest>', ''.join(map(perm, names)) + '</manifest>')
open(p, 'w', encoding='utf-8').write(s)

# کتێبخانەی چوونەژوورەوەی گووگڵ
g = 'android/app/build.gradle'
s = open(g, encoding='utf-8').read()
s = s.replace('dependencies {', "dependencies {\n    implementation 'com.google.android.gms:play-services-auth:21.2.0'", 1)
open(g, 'w', encoding='utf-8').write(s)

# ئاوازەکانی زەنگ
import tones
tones.make('android/app/src/main/res/raw')
