# -*- coding: utf-8 -*-
RAW_PROMPT = """
═══════════════════════════
CATEGORY: FLASHLIGHT
═══════════════════════════

FLASHLIGHT_ON:
flashlight on, turn on flashlight, torch on, turn on torch,
flash on, light on, switch on torch, switch on flashlight,
open flashlight, flashlight please, torch please,
put the flashlight on, can you turn on the torch,
switch the light on, torch on please, lights on,
turn the flashlight on, turn the torch on,
hey turn on the torch, enable flashlight, enable torch

FLASHLIGHT_OFF:
flashlight off, turn off flashlight, torch off, turn off torch,
flash off, light off, switch off torch, switch off flashlight,
close flashlight, torch off please, put the flashlight off,
turn the torch off, switch the light off, lights off,
turn the flashlight off, disable flashlight, disable torch,
hey turn off the torch

FLASHLIGHT_TOGGLE:
toggle flashlight, toggle torch, flashlight toggle,
switch flashlight, flip the flashlight, flip the torch

═══════════════════════════
CATEGORY: VOLUME
═══════════════════════════

VOLUME_UP:
volume up, increase volume, raise volume, louder, turn it up,
volume high, sound up, make it louder, volume increase,
turn up the volume, increase the sound, raise the sound,
volume up please, sound louder, make the volume higher,
turn the volume up, more volume, higher volume,
can you raise the volume, crank up the volume

VOLUME_DOWN:
volume down, decrease volume, lower volume, quieter, turn it down,
volume low, sound down, make it quieter, volume decrease,
turn down the volume, decrease the sound, lower the sound,
volume down please, sound softer, make the volume lower,
turn the volume down, less volume, lower the volume

VOLUME_MAX:
max volume, maximum volume, full volume, volume full,
volume to max, turn volume to maximum, loudest volume,
volume hundred percent, blast the volume

VOLUME_MIN:
minimum volume, volume zero, volume to minimum,
lowest volume, volume to zero, no volume

VOLUME_MEDIA_UP:
media volume up, increase media volume, music louder,
raise media volume, music volume up

VOLUME_MEDIA_DOWN:
media volume down, decrease media volume, music quieter,
lower media volume, music volume down

VOLUME_RING_UP:
ringtone louder, ring volume up, increase ring volume,
raise ringtone volume, ringer louder

VOLUME_RING_DOWN:
ringtone quieter, ring volume down, decrease ring volume,
lower ringtone volume, ringer quieter

VOLUME_ALARM_UP:
alarm louder, alarm volume up, increase alarm volume,
raise alarm volume, alarm volume higher

VOLUME_ALARM_DOWN:
alarm quieter, alarm volume down, decrease alarm volume,
lower alarm volume, alarm volume lower

VOLUME_NOTIFICATION_UP:
notification volume up, increase notification volume,
notification louder, raise notification volume

VOLUME_NOTIFICATION_DOWN:
notification volume down, decrease notification volume,
notification quieter, lower notification volume

VOLUME_CALL_UP:
call volume up, increase call volume, earpiece louder,
raise call volume, in call volume up

VOLUME_CALL_DOWN:
call volume down, decrease call volume, earpiece quieter,
lower call volume, in call volume down

MUTE:
mute, mute the phone, silent mode, silence, sound off,
go silent, turn off sound, mute please, put it on silent,
silent the phone, turn the sound off, keep it silent,
enable silent mode, phone on silent

UNMUTE:
unmute, unmute the phone, sound on, unsilence, turn on sound,
unmute please, take off silent, disable silent mode,
sound back on, turn the sound on, remove silent mode

VIBRATE_MODE:
vibrate mode, set to vibrate, vibrate only,
enable vibrate mode, switch to vibrate, phone on vibrate,
vibrate please, put it on vibrate

RING_MODE:
ring mode, set to ring, enable ringing, switch to ring mode,
phone on ring, ring please, normal mode

═══════════════════════════
CATEGORY: DO NOT DISTURB
═══════════════════════════

DND_ON:
do not disturb, dnd on, enable do not disturb,
turn on dnd, do not disturb mode, quiet mode on,
enable quiet mode, turn on quiet mode, dnd please,
focus mode on, no interruptions

DND_OFF:
disable do not disturb, dnd off, turn off dnd,
disable quiet mode, turn off quiet mode, dnd off please,
focus mode off, allow interruptions, notifications on

DND_PRIORITY:
do not disturb priority only, dnd priority,
priority interruptions only, allow priority only

DND_ALARMS_ONLY:
do not disturb alarms only, dnd alarms only,
alarms only mode, only alarms please

═══════════════════════════
CATEGORY: DISPLAY AND BRIGHTNESS
═══════════════════════════

BRIGHTNESS_UP:
brightness up, increase brightness, brighter,
turn up brightness, make it brighter, brightness higher,
more brightness, raise brightness, screen brighter

BRIGHTNESS_DOWN:
brightness down, decrease brightness, dimmer,
turn down brightness, make it dimmer, brightness lower,
less brightness, lower brightness, screen dimmer

BRIGHTNESS_MAX:
max brightness, maximum brightness, full brightness,
brightness to max, brightest screen

BRIGHTNESS_MIN:
minimum brightness, lowest brightness, dim screen,
brightness to minimum, darkest screen

AUTO_BRIGHTNESS_ON:
auto brightness on, enable auto brightness,
automatic brightness, adaptive brightness on,
turn on auto brightness

AUTO_BRIGHTNESS_OFF:
auto brightness off, disable auto brightness,
manual brightness, adaptive brightness off,
turn off auto brightness

DARK_MODE_ON:
dark mode on, enable dark mode, switch to dark mode,
turn on dark mode, night mode on, dark theme,
enable dark theme, go dark

DARK_MODE_OFF:
dark mode off, disable dark mode, switch to light mode,
turn off dark mode, night mode off, light theme,
enable light theme, go light

NIGHT_LIGHT_ON:
night light on, enable night light, blue light filter on,
reading mode on, warm display, eye comfort on,
reduce blue light

NIGHT_LIGHT_OFF:
night light off, disable night light, blue light filter off,
reading mode off, eye comfort off, normal display colors

AUTO_ROTATE_ON:
auto rotate on, enable auto rotate, screen rotation on,
allow rotation, turn on auto rotate, rotate screen

AUTO_ROTATE_OFF:
auto rotate off, disable auto rotate, screen rotation off,
lock rotation, turn off auto rotate, lock screen rotation,
portrait mode, landscape lock

SCREEN_TIMEOUT_15:
screen timeout 15 seconds, set screen timeout to 15 seconds,
sleep after 15 seconds, display off after 15 seconds

SCREEN_TIMEOUT_30:
screen timeout 30 seconds, set screen timeout to 30 seconds,
sleep after 30 seconds, display off after 30 seconds

SCREEN_TIMEOUT_1MIN:
screen timeout 1 minute, set screen timeout to one minute,
sleep after one minute, display off after one minute

SCREEN_TIMEOUT_2MIN:
screen timeout 2 minutes, set screen timeout to two minutes,
sleep after two minutes, display off after two minutes

SCREEN_TIMEOUT_5MIN:
screen timeout 5 minutes, set screen timeout to five minutes,
sleep after five minutes, display off after five minutes

SCREEN_TIMEOUT_NEVER:
screen timeout never, keep screen on, always on display,
never turn off screen, screen always on

SCREEN_ON:
turn on screen, wake up screen, wake screen,
turn on display, light up screen

SCREEN_OFF:
turn off screen, sleep, screen off, lock screen,
turn off display, sleep now, screen sleep

FONT_SIZE_SMALL:
small font, smaller text, decrease font size,
smaller font size, font size small

FONT_SIZE_DEFAULT:
default font size, normal font, reset font size,
medium font size, normal text size

FONT_SIZE_LARGE:
large font, bigger text, increase font size,
larger font size, font size large, text bigger

FONT_SIZE_LARGEST:
largest font, biggest text, maximum font size,
font size largest, text biggest

DISPLAY_SIZE_SMALL:
small display size, smaller icons, decrease display size,
compact display, smaller screen elements

DISPLAY_SIZE_DEFAULT:
default display size, normal display size, reset display size,
normal icon size

DISPLAY_SIZE_LARGE:
large display size, bigger icons, increase display size,
larger screen elements, bigger interface

SCREENSHOT:
screenshot, take a screenshot, take screenshot, capture screen,
screen capture, capture the screen, screenshot please,
take a screen capture, screenie, snap the screen,
grab a screenshot, take a snap of the screen

SCREEN_RECORD_START:
start screen recording, record screen, screen record,
begin screen record, record my screen, screen recorder on,
capture my screen as video

SCREEN_RECORD_STOP:
stop screen recording, stop recording screen,
end screen record, screen recorder off, stop capturing screen

═══════════════════════════
CATEGORY: CONNECTIVITY
═══════════════════════════

WIFI_ON:
wifi on, turn on wifi, enable wifi, wireless on,
switch on wifi, wifi please, connect to wifi,
turn on wireless, enable wireless

WIFI_OFF:
wifi off, turn off wifi, disable wifi, wireless off,
switch off wifi, disconnect wifi, turn off wireless,
disable wireless

WIFI_TOGGLE:
toggle wifi, switch wifi, flip wifi, wifi switch

BLUETOOTH_ON:
bluetooth on, turn on bluetooth, enable bluetooth,
switch on bluetooth, bt on, enable bt, bluetooth please,
turn on bt, pair bluetooth

BLUETOOTH_OFF:
bluetooth off, turn off bluetooth, disable bluetooth,
switch off bluetooth, bt off, disable bt,
turn off bt, bluetooth disconnect

BLUETOOTH_TOGGLE:
toggle bluetooth, switch bluetooth, flip bluetooth,
bluetooth switch, bt toggle

MOBILE_DATA_ON:
mobile data on, turn on mobile data, enable mobile data,
data on, turn on data, enable data, cellular on,
turn on cellular, mobile network on, internet on,
enable internet, net on

MOBILE_DATA_OFF:
mobile data off, turn off mobile data, disable mobile data,
data off, turn off data, disable data, cellular off,
turn off cellular, mobile network off, internet off,
disable internet, net off

MOBILE_DATA_TOGGLE:
toggle mobile data, switch mobile data, data toggle,
flip mobile data

AIRPLANE_MODE_ON:
airplane mode on, turn on airplane mode, enable airplane mode,
flight mode on, enable flight mode, turn on flight mode,
offline mode on, plane mode on

AIRPLANE_MODE_OFF:
airplane mode off, turn off airplane mode, disable airplane mode,
flight mode off, disable flight mode, turn off flight mode,
offline mode off, plane mode off

AIRPLANE_MODE_TOGGLE:
toggle airplane mode, switch airplane mode,
flip airplane mode, airplane mode switch

HOTSPOT_ON:
hotspot on, turn on hotspot, enable hotspot,
personal hotspot on, mobile hotspot on,
tethering on, wifi hotspot on, share internet,
turn on tethering, enable tethering

HOTSPOT_OFF:
hotspot off, turn off hotspot, disable hotspot,
personal hotspot off, mobile hotspot off,
tethering off, wifi hotspot off, stop sharing internet,
turn off tethering, disable tethering

HOTSPOT_TOGGLE:
toggle hotspot, switch hotspot, flip hotspot

NFC_ON:
nfc on, turn on nfc, enable nfc, near field on,
nfc please, enable near field communication

NFC_OFF:
nfc off, turn off nfc, disable nfc, near field off,
disable near field communication

NFC_TOGGLE:
toggle nfc, switch nfc, nfc switch

LOCATION_ON:
location on, turn on location, enable location,
gps on, enable gps, turn on gps, location services on,
enable location services, find my location

LOCATION_OFF:
location off, turn off location, disable location,
gps off, disable gps, turn off gps, location services off,
disable location services

LOCATION_TOGGLE:
toggle location, switch location, location switch, gps toggle

VPN_ON:
vpn on, turn on vpn, connect vpn, enable vpn,
vpn connect, start vpn

VPN_OFF:
vpn off, turn off vpn, disconnect vpn, disable vpn,
vpn disconnect, stop vpn

USB_TETHERING_ON:
usb tethering on, enable usb tethering, share internet via usb,
usb internet sharing on

USB_TETHERING_OFF:
usb tethering off, disable usb tethering,
stop internet via usb, usb internet sharing off

BLUETOOTH_TETHERING_ON:
bluetooth tethering on, enable bluetooth tethering,
share internet via bluetooth, bt tethering on

BLUETOOTH_TETHERING_OFF:
bluetooth tethering off, disable bluetooth tethering,
stop internet via bluetooth, bt tethering off

WIFI_DIRECT_ON:
wifi direct on, enable wifi direct, peer to peer wifi,
wifi p2p on

WIFI_DIRECT_OFF:
wifi direct off, disable wifi direct, wifi p2p off

SYNC_ON:
sync on, enable sync, auto sync on,
turn on sync, enable auto sync, sync my accounts

SYNC_OFF:
sync off, disable sync, auto sync off,
turn off sync, disable auto sync, stop syncing

═══════════════════════════
CATEGORY: BATTERY
═══════════════════════════

BATTERY_SAVER_ON:
battery saver on, enable battery saver, power saver on,
low power mode on, save battery, battery saving mode,
turn on battery saver, enable power saving

BATTERY_SAVER_OFF:
battery saver off, disable battery saver, power saver off,
low power mode off, normal power mode,
turn off battery saver, disable power saving

BATTERY_STATUS:
battery status, battery percentage, how much battery,
battery level, check battery, how is my battery,
battery info, what is my battery

ADAPTIVE_BATTERY_ON:
adaptive battery on, enable adaptive battery,
smart battery on, intelligent battery on

ADAPTIVE_BATTERY_OFF:
adaptive battery off, disable adaptive battery,
smart battery off, intelligent battery off

BATTERY_PERCENTAGE_SHOW:
show battery percentage, display battery percentage,
battery percentage on, show battery level

BATTERY_PERCENTAGE_HIDE:
hide battery percentage, battery percentage off,
hide battery level

═══════════════════════════
CATEGORY: APPS
═══════════════════════════

OPEN_APP:
open [app], launch [app], start [app], go to [app],
show [app], [app] open, open the [app], open [app] app,
start the [app], can you open [app], take me to [app],
switch to [app], bring up [app], i want to open [app],
hey open [app], open up [app]

CLOSE_APP:
close [app], close the [app], shut [app], quit [app],
exit [app], kill [app], close [app] app, shut down [app],
stop [app], get rid of [app]

FORCE_STOP_APP:
force stop [app], force close [app], forcefully stop [app],
forcefully close [app], hard stop [app], terminate [app]

CLEAR_CACHE:
clear cache, clear cache [app], clean cache, delete cache,
remove cache, cache clear, clear the cache, clear app cache,
clean the cache, clear [app] cache, wipe cache,
free up space, clear storage, empty cache

CLEAR_DATA:
clear data [app], clear app data [app], wipe data [app],
delete app data [app], reset [app] data, clear [app] data

UNINSTALL_APP:
uninstall [app], remove [app], delete [app] app,
uninstall the [app], remove the [app] app,
get rid of [app] app, delete [app]

DISABLE_APP:
disable [app], turn off [app], deactivate [app],
disable the [app] app

ENABLE_APP:
enable [app], turn on [app], activate [app],
enable the [app] app, re-enable [app]

APP_INFO:
app info [app], [app] app info, show [app] info,
[app] details, app settings [app], open [app] settings,
[app] app settings, app information [app]

APP_PERMISSIONS:
app permissions [app], [app] permissions,
manage [app] permissions, show [app] permissions,
permission settings [app]

APP_NOTIFICATIONS:
[app] notifications, notification settings [app],
manage [app] notifications, [app] notification settings

UPDATE_APP:
update [app], check for updates [app],
update the [app] app, upgrade [app]

UPDATE_ALL_APPS:
update all apps, update all, check all updates,
upgrade all apps

PIN_APP:
pin [app], screen pin [app], lock to [app],
pin the [app] screen, app pinning [app]

UNPIN_APP:
unpin app, stop pinning, exit pinned mode,
unpin screen, turn off screen pinning

SWITCH_APP:
switch to [app], go to [app], switch app,
previous app, next app, switch between apps

RECENT_APPS:
recent apps, recents, show recent apps, open recents,
recent applications, task manager, app switcher,
show open apps

CLEAR_RECENTS:
clear recents, clear recent apps, close all apps,
clear all recent apps, remove all recents,
dismiss all apps, close everything,
clear the recents, wipe recents

SPLIT_SCREEN:
split screen, enable split screen, split view,
multi window, two apps at once, split screen mode,
enable multi window, side by side apps

EXIT_SPLIT_SCREEN:
exit split screen, disable split screen, single app,
exit multi window, close split view, full screen

PICTURE_IN_PICTURE:
picture in picture, pip mode, floating window,
mini window, pop out video, float the video

═══════════════════════════
CATEGORY: NAVIGATION
═══════════════════════════

GO_BACK:
back, go back, previous, return, go to previous,
take me back, one step back, go one step back,
navigate back, press back

GO_HOME:
home, go home, home screen, go to home, home page,
take me home, go to home screen, back to home,
home button, main screen

RECENT_APPS:
recents, recent apps, open recents, task switcher,
show open apps, app switcher

SCROLL_UP:
scroll up, go up, move up, scroll to top, page up,
swipe up, scroll higher, go to the top, scroll all the way up

SCROLL_DOWN:
scroll down, go down, move down, scroll to bottom, page down,
swipe down, scroll lower, go to the bottom,
scroll all the way down

SCROLL_LEFT:
scroll left, swipe left, go left, move left, slide left

SCROLL_RIGHT:
scroll right, swipe right, go right, move right, slide right

SCROLL_TO_TOP:
scroll to top, go to the top, jump to top,
beginning of page, top of page, go to beginning

SCROLL_TO_BOTTOM:
scroll to bottom, go to the bottom, jump to bottom,
end of page, bottom of page, go to end

NOTIFICATIONS_OPEN:
open notifications, notifications, show notifications,
pull down notifications, notification panel,
notification shade, expand notifications

QUICK_SETTINGS_OPEN:
quick settings, open quick settings, quick panel,
control center, settings panel, pull down settings

STATUSBAR_EXPAND:
pull down status bar, expand status bar,
show status bar, pull down from top

STATUSBAR_COLLAPSE:
collapse status bar, close status bar,
hide notification panel, collapse notifications,
close notification panel

═══════════════════════════
CATEGORY: CALLS
═══════════════════════════

MAKE_CALL:
call [contact], dial [contact], phone [contact],
ring [contact], make a call to [contact],
call [contact] please, give [contact] a call,
i want to call [contact], can you call [contact],
call [contact] now

CALL_BACK:
call back, return the call, call them back,
redial, dial again, call again, callback

CALL_EMERGENCY:
call emergency, call 112, call 911, call 100, call 108,
emergency call, sos call, call ambulance, call police,
call fire brigade

ANSWER_CALL:
answer call, pick up, answer, receive call,
answer the phone, pick up the call

REJECT_CALL:
reject call, decline call, reject the call,
decline the call, hang up, refuse call, ignore call

END_CALL:
end call, hang up, end the call, disconnect call,
cut the call, finish call, terminate call

MUTE_CALL:
mute call, mute microphone during call, silence my mic,
mute myself on call, disable mic on call

UNMUTE_CALL:
unmute call, unmute microphone, enable mic on call,
unmute myself on call, mic on

SPEAKER_ON:
speaker on, enable speaker, speakerphone on,
turn on speaker, loudspeaker on, hands free on

SPEAKER_OFF:
speaker off, disable speaker, speakerphone off,
turn off speaker, loudspeaker off, hands free off

HOLD_CALL:
hold call, put on hold, call on hold,
pause the call, hold please

RESUME_CALL:
resume call, take off hold, unhold call,
resume the call, continue call

CALL_LOGS:
call logs, call history, recent calls,
show call history, open call log, dialer history

VOICEMAIL:
voicemail, check voicemail, open voicemail,
listen to voicemail, voicemail messages

═══════════════════════════
CATEGORY: MESSAGING
═══════════════════════════

SEND_MESSAGE:
message [contact], text [contact], send message to [contact],
send text to [contact], sms [contact],
whatsapp [contact], send whatsapp to [contact],
send sms to [contact], compose message to [contact]

SEND_EMAIL:
email [contact], send email to [contact],
compose email to [contact], mail [contact],
send mail to [contact]

OPEN_MESSAGES:
open messages, messages, sms, text messages,
open sms, inbox, open inbox, message app

OPEN_EMAIL:
open email, email, gmail, open gmail, mail,
open mail, email inbox, check email

READ_MESSAGES:
read messages, show messages, check messages,
unread messages, show unread messages

REPLY_MESSAGE:
reply, reply to message, send reply,
reply to this message, write reply

═══════════════════════════
CATEGORY: CAMERA
═══════════════════════════

OPEN_CAMERA:
open camera, camera, take a photo, take a picture,
take a selfie, selfie, start camera,
launch camera, i want to take a photo

TAKE_PHOTO:
take photo, capture photo, click photo, snap photo,
take a picture, click a picture, photo please,
click picture, snap a photo

TAKE_SELFIE:
take selfie, selfie, front camera photo, take a selfie,
self portrait, selfie please, click selfie

SWITCH_CAMERA:
switch camera, flip camera, front camera, back camera,
rear camera, selfie mode, switch to front camera,
switch to back camera, rotate camera

TAKE_VIDEO:
record video, start video, take video, video mode,
switch to video, record, start recording

STOP_VIDEO:
stop video, stop recording, end video, finish recording,
stop recording video

PHOTO_MODE:
photo mode, switch to photo, camera mode,
back to photo, stop video mode

NIGHT_MODE:
night mode, low light mode, night camera,
enable night mode, dark photo mode

PORTRAIT_MODE:
portrait mode, blur background, bokeh mode,
depth effect, portrait photo

PANORAMA_MODE:
panorama, panorama mode, wide photo,
wide angle photo, take panorama

SLOW_MOTION:
slow motion, slo mo, slow mo video,
slow motion video, slow mo mode

TIME_LAPSE:
time lapse, timelapse, time lapse video,
speed up video, time lapse mode

PRO_MODE:
pro mode, manual mode, professional mode,
camera pro settings, manual camera

QR_SCAN:
scan qr code, qr code, qr scan, scan code,
scan barcode, barcode scan, read qr

DOCUMENT_SCAN:
scan document, document scanner, scan a document,
document scan, scan paper, scan page

ZOOM_IN:
zoom in, get closer, more zoom, increase zoom,
zoom in please, magnify

ZOOM_OUT:
zoom out, get further, less zoom, decrease zoom,
zoom out please, wide angle

OPEN_GALLERY:
open gallery, gallery, show photos, my photos,
photo gallery, view photos, pictures

DELETE_PHOTO:
delete photo, remove photo, delete this photo,
trash photo, delete picture, remove picture

SHARE_PHOTO:
share photo, share this photo, send photo,
share picture, share image, send picture

SET_WALLPAPER:
set as wallpaper, wallpaper, set wallpaper,
use as wallpaper, make wallpaper, set as background

═══════════════════════════
CATEGORY: ALARMS AND TIMERS
═══════════════════════════

SET_ALARM:
set alarm, set an alarm, alarm at [time],
wake me up at [time], set alarm for [time],
create alarm, add alarm, morning alarm,
put an alarm for [time]

CANCEL_ALARM:
cancel alarm, remove alarm, delete alarm,
stop alarm, disable alarm, turn off alarm,
cancel the alarm

SNOOZE_ALARM:
snooze, snooze alarm, snooze please, five more minutes,
ten more minutes, snooze for five minutes

DISMISS_ALARM:
dismiss alarm, stop alarm, turn off alarm,
alarm off, stop ringing

SET_TIMER:
set timer, start timer, timer for [duration],
create timer, countdown, start countdown,
set a timer for [duration]

PAUSE_TIMER:
pause timer, hold timer, stop timer temporarily,
freeze timer, timer pause

RESUME_TIMER:
resume timer, continue timer, unpause timer,
restart timer, timer resume

CANCEL_TIMER:
cancel timer, stop timer, delete timer,
clear timer, remove timer, end timer

STOPWATCH_START:
start stopwatch, stopwatch go, begin stopwatch,
stopwatch start, start timing, time it

STOPWATCH_STOP:
stop stopwatch, stopwatch stop, end timing,
finish stopwatch, halt stopwatch

STOPWATCH_RESET:
reset stopwatch, clear stopwatch, stopwatch reset,
start stopwatch over

STOPWATCH_LAP:
lap, record lap, lap time, mark lap

OPEN_CLOCK:
open clock, clock, open alarm, time app,
clock app, timer app

═══════════════════════════
CATEGORY: SETTINGS PAGES
═══════════════════════════

OPEN_SETTINGS:
open settings, settings, go to settings,
show settings, system settings, settings menu

SETTINGS_WIFI:
wifi settings, open wifi settings, wireless settings,
go to wifi settings, network settings wifi

SETTINGS_BLUETOOTH:
bluetooth settings, open bluetooth settings,
go to bluetooth settings, bt settings

SETTINGS_MOBILE_NETWORK:
mobile network settings, cellular settings,
network settings, sim settings, mobile data settings,
carrier settings, go to network settings

SETTINGS_SIM:
sim settings, dual sim settings, sim management,
sim card settings, manage sim

SETTINGS_HOTSPOT:
hotspot settings, tethering settings,
personal hotspot settings, open hotspot settings

SETTINGS_NFC:
nfc settings, open nfc settings, near field settings

SETTINGS_VPN:
vpn settings, open vpn settings, virtual private network settings

SETTINGS_DISPLAY:
display settings, screen settings, open display settings,
brightness settings, display and brightness

SETTINGS_WALLPAPER:
wallpaper settings, change wallpaper, wallpaper,
home screen wallpaper, lock screen wallpaper

SETTINGS_SOUND:
sound settings, audio settings, open sound settings,
ringtone settings, volume settings

SETTINGS_NOTIFICATIONS:
notification settings, open notification settings,
manage notifications, alert settings

SETTINGS_DND:
do not disturb settings, dnd settings,
quiet mode settings, open dnd settings

SETTINGS_APPS:
app settings, manage apps, application settings,
open app manager, installed apps, all apps

SETTINGS_DEFAULT_APPS:
default apps, set default apps, manage default apps,
default applications, choose default apps

SETTINGS_STORAGE:
storage settings, open storage settings,
memory settings, storage management, check storage

SETTINGS_BATTERY:
battery settings, open battery settings,
power settings, battery management, battery usage

SETTINGS_MEMORY:
memory settings, ram settings, open memory settings

SETTINGS_SECURITY:
security settings, open security settings,
lock screen settings, fingerprint settings,
face unlock settings, screen lock settings

SETTINGS_FINGERPRINT:
fingerprint settings, manage fingerprints,
add fingerprint, fingerprint manager

SETTINGS_FACE_UNLOCK:
face unlock settings, face recognition settings,
manage face data, face id settings

SETTINGS_SCREEN_LOCK:
screen lock settings, change screen lock, pin settings,
password settings, pattern settings, lock screen type

SETTINGS_ACCOUNTS:
account settings, manage accounts, google account,
accounts and sync, add account, remove account

SETTINGS_GOOGLE:
google settings, manage google account,
google account settings, open google account

SETTINGS_BACKUP:
backup settings, backup and restore, cloud backup,
backup data settings

SETTINGS_LANGUAGE:
language settings, change language, language and input,
keyboard settings, input settings

SETTINGS_DATE_TIME:
date and time settings, time settings, date settings,
timezone settings, automatic time settings

SETTINGS_ACCESSIBILITY:
accessibility settings, open accessibility,
accessibility options, special needs settings

SETTINGS_DEVELOPER:
developer options, developer settings,
open developer options, debug settings

SETTINGS_ABOUT:
about phone, about device, device info,
phone information, software info, open about phone

SETTINGS_SOFTWARE_UPDATE:
software update, system update, check for update,
update settings, os update, firmware update

SETTINGS_RESET:
reset settings, factory reset, open reset settings,
restore settings

SETTINGS_PRIVACY:
privacy settings, open privacy settings,
data privacy settings, permission manager

SETTINGS_LOCATION:
location settings, open location settings,
gps settings, location permissions

SETTINGS_PERMISSIONS:
permission settings, app permissions,
manage permissions, all permissions

SETTINGS_BIOMETRICS:
biometric settings, biometrics and security,
open biometric settings, face and fingerprint

SETTINGS_CAST:
cast settings, screen mirroring settings,
wireless display settings, chromecast settings

SETTINGS_PRINTING:
printing settings, open printing settings,
print services, manage printers

SETTINGS_EMERGENCY:
emergency settings, emergency information,
medical id settings, sos settings

SETTINGS_DIGITAL_WELLBEING:
digital wellbeing, screen time, usage stats,
app timers, wellbeing settings, focus mode settings

SETTINGS_PARENTAL_CONTROLS:
parental controls, family link, child account settings,
manage child account

SETTINGS_WORK_PROFILE:
work profile settings, managed profile,
work apps settings, corporate settings

═══════════════════════════
CATEGORY: PHONE MANAGEMENT
═══════════════════════════

RESTART_PHONE:
restart phone, reboot phone, restart device,
reboot, restart my phone, reboot my device

POWER_OFF:
power off, shut down, turn off phone, switch off phone,
power down

POWER_MENU:
power menu, open power menu, hold power button,
shutdown menu, restart menu

LOCK_PHONE:
lock phone, lock screen, lock my phone,
screen lock, lock device, secure phone

UNLOCK_PHONE:
unlock phone, unlock screen, wake up phone,
turn on screen, wake phone

EMERGENCY_SOS:
emergency sos, sos, call emergency services,
send sos, emergency help, trigger sos

FIND_MY_PHONE:
find my phone, ring my phone, where is my phone,
locate my phone, find device, lost phone

RAM_CLEAN:
clean ram, clear memory, free up ram,
optimize memory, clean background, boost phone,
speed up phone, clear background apps

STORAGE_CLEAN:
clean storage, free up storage, clear storage,
optimize storage, storage cleanup, free up space

SYSTEM_UPDATE:
check for update, system update, update my phone,
software update, install update, check updates

CHANGE_WALLPAPER:
change wallpaper, set wallpaper, new wallpaper,
wallpaper please, home wallpaper, lock wallpaper

CHANGE_RINGTONE:
change ringtone, set ringtone, new ringtone,
ringtone settings, pick ringtone

CHANGE_FONT:
change font, font settings, font style,
different font, font type

PHONE_INFO:
phone info, device info, about this phone,
my phone details, imei number, serial number,
android version, model number

CAST_SCREEN:
cast screen, screen mirror, cast to tv,
mirror my screen, wireless display, chromecast,
cast my phone, share screen to tv

═══════════════════════════
CATEGORY: FILES
═══════════════════════════

OPEN_FILES:
open files, file manager, files, my files,
file explorer, storage explorer, browse files

OPEN_DOWNLOADS:
open downloads, downloads, my downloads,
download folder, show downloads

CREATE_FOLDER:
create folder, new folder, make folder,
create directory, add folder

DELETE_FILE:
delete file, remove file, trash file,
delete this file, remove this file

RENAME_FILE:
rename file, rename this file, change file name

MOVE_FILE:
move file, move this file to [location],
transfer file, relocate file

COPY_FILE:
copy file, copy this file, duplicate file,
make a copy of this file

SHARE_FILE:
share file, send file, share this file,
share document, send document

ZIP_FILE:
zip file, compress file, create archive,
make zip, compress this

UNZIP_FILE:
unzip, extract, unzip file, extract archive,
decompress file, unzip this

═══════════════════════════
CATEGORY: MEDIA PLAYBACK
═══════════════════════════

PLAY_MUSIC:
play music, play song, play [song name],
music on, start music, play [artist], play [playlist]

PAUSE_MUSIC:
pause music, pause song, music pause,
stop music temporarily, pause the music

STOP_MUSIC:
stop music, music off, stop playing,
stop song, end music

NEXT_SONG:
next song, skip song, skip, next track,
forward song, next please, skip this song

PREVIOUS_SONG:
previous song, go back song, back track,
previous track, play previous, last song

SHUFFLE_ON:
shuffle on, enable shuffle, shuffle songs,
random play, play randomly, shuffle music

SHUFFLE_OFF:
shuffle off, disable shuffle, stop shuffling,
sequential play, play in order

REPEAT_ON:
repeat on, enable repeat, loop song, repeat this,
play again and again, loop music

REPEAT_OFF:
repeat off, disable repeat, stop repeating,
no repeat, play once

PLAY_PAUSE:
play pause, toggle play, play or pause,
toggle music, music toggle

OPEN_SPOTIFY:
open spotify, spotify, play spotify, music on spotify

OPEN_YOUTUBE_MUSIC:
open youtube music, youtube music, music on youtube

OPEN_GAANA:
open gaana, gaana, play gaana

OPEN_JIO_SAAVN:
open jiosaavn, jiosaavn, jio saavn, play jiosaavn

MEDIA_FAST_FORWARD:
fast forward, forward ten seconds, skip ahead,
jump forward, fast forward please

MEDIA_REWIND:
rewind, back ten seconds, go back in video,
jump back, rewind please

═══════════════════════════
CATEGORY: GOOGLE ASSISTANT ONLINE COMMANDS
═══════════════════════════

SEARCH_WEB:
search [query], search for [query], google [query],
look up [query], find [query], web search [query],
search online [query], browse [query]

WEATHER:
weather, weather today, weather forecast,
how is the weather, what is the weather,
will it rain today, temperature today,
what is the temperature, weather in [location]

NEWS:
news, latest news, today news, current news,
show me the news, what is happening, headlines,
top news, news today

SPORTS_SCORES:
sports scores, cricket score, football score,
ipl score, match score, live score,
how did [team] do, [team] score today

CALCULATE:
calculate [expression], what is [expression],
calculator, compute [expression], math [expression],
solve [expression], what is [number] plus [number]

CONVERT_UNITS:
convert [amount] [unit] to [unit], unit conversion,
how many [unit] in [unit], [amount] [unit] in [unit],
measurement conversion

CURRENCY_CONVERT:
convert [amount] [currency] to [currency],
exchange rate, how much is [currency] in [currency],
currency conversion, money conversion

TRANSLATE:
translate [text], translate to [language],
how do you say [text] in [language],
what is [text] in [language], language translation

DEFINITION:
define [word], what does [word] mean, definition of [word],
meaning of [word], what is [word], dictionary [word]

SET_REMINDER:
remind me to [task], set reminder, remind me at [time],
create reminder, add reminder, reminder for [task]

OPEN_CALENDAR:
open calendar, calendar, my schedule, my events,
what is on my calendar, show my schedule, today events

CREATE_EVENT:
create event, add event, new event, calendar event,
schedule event, add to calendar, create meeting

NAVIGATE_TO:
navigate to [location], directions to [location],
take me to [location], how to get to [location],
route to [location], map to [location], go to [location]

NEARBY_PLACES:
nearby [place], find [place] near me,
[place] near me, closest [place], nearest [place]

CALL_BUSINESS:
call [business], phone [business], ring [business],
contact [business], dial [business]

PLAY_YOUTUBE:
play [video] on youtube, youtube [video], search youtube,
find [video] on youtube, watch [video]

PLAY_NETFLIX:
play [show] on netflix, netflix [show],
watch [show] on netflix, open [show] on netflix

PLAY_HOTSTAR:
play [show] on hotstar, hotstar [show],
watch on hotstar, open hotstar and play [show]

SEND_WHATSAPP:
whatsapp [contact], send whatsapp to [contact],
message [contact] on whatsapp, whatsapp message to [contact]

READ_NOTIFICATIONS:
read notifications, what are my notifications,
read my notifications, show my alerts, pending notifications

OPEN_MAPS:
open maps, google maps, maps, directions,
open navigation, maps please

OPEN_PLAY_STORE:
open play store, play store, app store,
google play, install apps, open google play

OPEN_DRIVE:
open google drive, drive, google drive,
my files on drive, cloud files

OPEN_PHOTOS:
open google photos, google photos, photos app,
my photos, cloud photos

OPEN_DOCS:
open google docs, google docs, documents,
my documents, word documents

OPEN_SHEETS:
open google sheets, google sheets, spreadsheets,
my spreadsheets, open spreadsheet

OPEN_SLIDES:
open google slides, google slides, presentations,
my presentations, open presentation

OPEN_MEET:
open google meet, google meet, video call,
meet app, start video meeting

OPEN_CLASSROOM:
open google classroom, classroom, my classes,
google classroom, education app

SET_LANGUAGE:
change language to [language], set language,
switch to [language], language [language],
speak in [language]

═══════════════════════════
CATEGORY: NOTIFICATIONS
═══════════════════════════

CLEAR_NOTIFICATIONS:
clear notifications, clear all notifications,
dismiss notifications, remove all notifications,
clear notification panel, wipe notifications

CLEAR_ONE_NOTIFICATION:
clear this notification, dismiss this notification,
remove this notification, delete this notification

OPEN_NOTIFICATION:
open this notification, expand notification,
tap notification, open this alert

NOTIFICATION_HISTORY:
notification history, recent notifications,
past notifications, show notification history

SNOOZE_NOTIFICATION:
snooze notification, remind me later about this,
notification snooze, delay notification

DO_NOT_DISTURB_EXCEPTIONS:
dnd exceptions, do not disturb exceptions,
allow exceptions in dnd, priority callers

═══════════════════════════
CATEGORY: ACCESSIBILITY
═══════════════════════════

TALKBACK_ON:
talkback on, enable talkback, turn on talkback,
screen reader on, enable screen reader,
voice accessibility on

TALKBACK_OFF:
talkback off, disable talkback, turn off talkback,
screen reader off, disable screen reader

MAGNIFICATION_ON:
magnification on, zoom accessibility on,
enable magnification, screen zoom on,
accessibility zoom on

MAGNIFICATION_OFF:
magnification off, zoom accessibility off,
disable magnification, screen zoom off

COLOR_INVERSION_ON:
color inversion on, invert colors, color invert,
negative colors, invert display

COLOR_INVERSION_OFF:
color inversion off, normal colors, disable invert,
restore colors

COLOR_CORRECTION_ON:
color correction on, enable color correction,
colorblind mode on, accessibility colors on

COLOR_CORRECTION_OFF:
color correction off, disable color correction,
colorblind mode off, normal color vision

HIGH_CONTRAST_ON:
high contrast on, enable high contrast,
high contrast text, bold contrast on

HIGH_CONTRAST_OFF:
high contrast off, disable high contrast,
normal contrast, high contrast text off

FONT_BOLD_ON:
bold text on, enable bold text, thicker text,
bold fonts on, make text bold

FONT_BOLD_OFF:
bold text off, disable bold text, normal text thickness,
bold fonts off

SWITCH_ACCESS_ON:
switch access on, enable switch access,
switch control on, assistive switch on

SWITCH_ACCESS_OFF:
switch access off, disable switch access,
switch control off, assistive switch off

ONE_HANDED_MODE_ON:
one handed mode on, enable one handed mode,
single hand mode on, one hand operation on,
reach mode on

ONE_HANDED_MODE_OFF:
one handed mode off, disable one handed mode,
single hand mode off, two handed mode, reach mode off

═══════════════════════════
CATEGORY: PRIVACY AND SECURITY
═══════════════════════════

CHANGE_PIN:
change pin, update pin, new pin, change my pin,
set new pin, modify pin

CHANGE_PASSWORD:
change password, update password, new password,
set new password, modify password

CHANGE_PATTERN:
change pattern, update pattern, new unlock pattern,
set new pattern, modify pattern

LOCK_NOW:
lock now, lock immediately, lock the phone now,
secure now, lock phone now

FACE_UNLOCK_SETUP:
set up face unlock, face id setup, face recognition setup,
add face, configure face unlock

FINGERPRINT_ADD:
add fingerprint, new fingerprint, register fingerprint,
add finger, fingerprint setup

FINGERPRINT_REMOVE:
remove fingerprint, delete fingerprint,
clear fingerprints, remove all fingerprints

APP_LOCK:
lock [app], app lock [app], secure [app],
password protect [app], lock this app

TWO_STEP_VERIFICATION:
two step verification, 2fa, two factor authentication,
enable 2fa, setup two factor

PRIVATE_DNS:
private dns settings, open private dns,
dns settings, secure dns

═══════════════════════════
CATEGORY: TEACH AND LEARN
═══════════════════════════

TEACH_START:
teach, learn this, remember this, teach me,
teach panda, add command, new command,
record this command, learn command, memorize this

TEACH_STOP:
done, finish teaching, stop teaching, end recording,
i am done teaching, that is all, save this command

TEACH_CANCEL:
cancel teaching, forget this, discard, cancel command,
do not save, start over teaching

LIST_COMMANDS:
what can you do, list commands, show commands,
all commands, what commands, what do you know,
what can panda do, capabilities

DELETE_COMMAND:
delete command [name], forget command [name],
remove command [name], delete this command,
forget this command

═══════════════════════════
CATEGORY: PANDA SESSION
═══════════════════════════

WAKE:
panda, hey panda, ok panda, yo panda,
panda wake up, panda listen, panda are you there,
panda help

STOP_SESSION:
stop, exit, done, that is all, finish, end, quit,
close, i am done, nothing else, that is enough,
stop now, ok done, end session, close session,
goodbye panda, bye panda, see you panda

REPEAT_COMMAND:
repeat, say that again, do it again, repeat please,
one more time, again

HELP:
help, what can you do, i need help, panda help,
list features, how do you work
"""
