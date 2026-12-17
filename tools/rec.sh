. /d/gradle-home/navtest.sh
REC=/d/OneKosh/video/rec
# rec NAME SECONDS : records the screen while the caller runs actions, then pulls the file
rec_start(){ $A shell rm -f /sdcard/$1.mp4; $A shell screenrecord --size 720x1600 --bit-rate 10000000 --time-limit $2 /sdcard/$1.mp4 & RP=$!; sleep 1; }
rec_end(){ wait $RP; sleep 1; $A pull /sdcard/$1.mp4 "D:/OneKosh/video/rec/$1.mp4" >/dev/null 2>&1; ls -la $REC/$1.mp4 | awk '{print $5, $9}'; }
swipe_up(){ $A shell input swipe 540 1800 540 ${1:-900} ${2:-600}; sleep 0.8; }
swipe_down(){ $A shell input swipe 540 700 540 ${1:-1700} ${2:-600}; sleep 0.8; }
top(){ for i in 1 2 3 4; do $A shell input swipe 540 600 540 2000 120; done; sleep 0.5; }
