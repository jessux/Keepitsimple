set -x
P=com.keepitsimple; D=/data/data/$P
adb root; sleep 3; adb wait-for-device
adb shell wm size 1080x1920; adb shell wm density 420
adb install -r kis.apk
for p in RECORD_AUDIO POST_NOTIFICATIONS; do adb shell pm grant $P android.permission.$p; done
python3 - <<'P'
import json,datetime as d,html
n=d.datetime.utcnow().replace(minute=0,second=0,microsecond=0)
t=lambda k,h,m=0:(n+d.timedelta(days=k)).replace(hour=h,minute=m).strftime('%Y-%m-%dT%H:%M')
L=[("Appeler Paul",t(1,18)),("Rendez-vous dentiste",t(2,14)),("Sortir les poubelles",t(3,20)),("Payer la facture d'électricité",t(4,9)),("Acheter un cadeau pour Léa",t(8,10,30)),("Rendre les livres à la bibliothèque",t(12,17))]
j=json.dumps([dict(id=1000+i,title=a,due=b,done=False,num=i+1) for i,(a,b) in enumerate(L)],ensure_ascii=False)
open('tasks.xml','w').write("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map><string name=\"list\">"+html.escape(j)+"</string></map>")
open('app.xml','w').write("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map><boolean name=\"onboarded\" value=\"true\" /></map>")
P
mkdir -p out
adb shell settings put global sysui_demo_allowed 1
demo(){ adb shell am broadcast -a com.android.systemui.demo -e command "$@" >/dev/null; }
demo enter; demo clock -e hhmm 0930; demo notifications -e visible false; demo battery -e level 100 -e plugged false; demo network -e wifi show -e level 4 -e mobile hide
shot(){ adb exec-out screencap -p > out/$1.png; adb shell dumpsys activity activities | grep -m1 ResumedActivity >> out/etat.txt; }
tap(){ adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb pull /sdcard/u.xml u.xml >/dev/null; XY=$(python3 - "$1" <<'P'
import re,sys
s=open('u.xml').read()
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',s):
    if re.search(sys.argv[1],m[1]): a=list(map(int,m.groups()[1:])); print((a[0]+a[2])//2,(a[1]+a[3])//2); break
P
); echo "tap $1 -> $XY" >> out/etat.txt; adb shell input tap $XY; sleep 3; }
adb shell monkey -p $P -c android.intent.category.LAUNCHER 1; sleep 8; shot 0-presentation
tap Suivant; shot 0b-presentation
adb shell am force-stop $P
U=$(adb shell stat -c %u $D | tr -d '\r')
adb shell mkdir -p $D/shared_prefs
for f in tasks app; do adb push $f.xml $D/shared_prefs/$f.xml; done
adb shell "rm -f $D/databases/*; chown -R $U:$U $D/shared_prefs; chmod 660 $D/shared_prefs/*.xml; restorecon -R $D"
adb shell am start -W -n $P/.MainActivity; sleep 5; shot 1-liste; sleep 4; shot 1b-liste
tap "^Version complète$"; shot 2-version
adb shell input keyevent BACK; sleep 2
tap "^Rendez-vous"; shot 3-modifier
tap "Ne se répète pas"; shot 3b-choix; tap "Chaque semaine"; tap Enregistrer; sleep 2; shot 3c-bloque
adb shell input keyevent BACK; sleep 2
adb shell am start-foreground-service -n $P/.AlarmService --es title "Sortir\ le\ gâteau" --el id 5; sleep 3; shot 4-reveil-notif
adb shell dumpsys activity services $P | grep -E 'isForeground|types=' >> out/etat.txt
adb shell am start -n $P/.AlarmActivity --es title "Sortir\ le\ gâteau"; sleep 3; shot 4-reveil
tap "(?i)arrêter"; adb shell dumpsys activity services $P | grep -c AlarmService >> out/etat.txt; shot 4c
adb shell am start -n $P/.DictateActivity -f 0x10008000; sleep 5; shot 5-widget
adb logcat -d | grep -E 'AndroidRuntime|FATAL|BillingClient|SecurityException.*keepit' | tail -60 > out/log.txt
true
