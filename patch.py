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
names = ['READ_CONTACTS', 'WRITE_CONTACTS', 'CALL_PHONE', 'USE_FULL_SCREEN_INTENT', 'POST_NOTIFICATIONS', 'WAKE_LOCK']
s = s.replace('</manifest>', ''.join(map(perm, names)) + '</manifest>')
open(p, 'w', encoding='utf-8').write(s)
