export MSYS_NO_PATHCONV=1
A=/d/sdk/platform-tools/adb.exe
U=/d/gradle-home/u.xml
dump(){ $A shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; $A shell cat /sdcard/u.xml > $U; }
center(){ grep -o "$1[^>]*bounds=\"[^\"]*\"" $U | head -1 | grep -o 'bounds="[^"]*"' | sed -E 's/bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]"/\1 \2 \3 \4/'; }
tapc(){ set -- $(center "$1"); [ -z "$1" ] && return 1; [ "$4" -gt 2080 ] && return 1; $A shell input tap $(( ($1+$3)/2 )) $(( ($2+$4)/2 )); sleep 1.3; }
tap(){ for i in 1 2 3 4 5 6; do dump; tapc "$1" && return 0; $A shell input swipe 540 1700 540 900 250; sleep 0.6; done; echo "   !! not found: $1"; return 1; }
tab(){ dump; set -- $(center "content-desc=\"$1\(, selected\)\?\""); $A shell input tap $(( ($1+$3)/2 )) $(( ($2+$4)/2 )); sleep 1.3; }
back(){ $A shell input keyevent 4; sleep 1.3; }
where(){ dump; local s=$(grep -o 'resource-id="screen_[a-z]*"' $U | head -1 | sed -E 's/.*screen_([a-z]*)"/\1/' | tr a-z A-Z); local sel=$(grep -o 'content-desc="[A-Za-z]*, selected"' $U | head -1 | sed -E 's/content-desc="([A-Za-z]*), selected"/\1/'); [ -z "$s" ] && { $A shell dumpsys window | grep -q "mCurrentFocus.*onekosh" && s=UNKNOWN || s=LEFT; }; echo "$s [tab: $sel]"; }
check(){ local got=$(where); if [ "$got" = "$1 [tab: $2]" ]; then echo "PASS  $3"; else echo "FAIL  $3 -> got '$got', want '$1 [tab: $2]'"; fi; }
