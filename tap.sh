# uso: tap.sh "texto" — toca no centro do elemento com esse text ou content-desc
adb shell uiautomator dump /sdcard/u.xml >/dev/null
b=$(adb shell cat /sdcard/u.xml | python3 -c "
import sys,re
x=sys.stdin.read(); t=sys.argv[1]
m=re.search(r'(?:text|content-desc)=\"'+re.escape(t)+r'\"[^>]*?bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',x)
print((int(m[1])+int(m[3]))//2,(int(m[2])+int(m[4]))//2) if m else print('')" "$1")
[ -n "$b" ] && adb shell input tap $b || echo "nao achou $1"
