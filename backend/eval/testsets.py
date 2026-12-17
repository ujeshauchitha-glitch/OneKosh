"""Hand-written test questions with their correct answers (synthetic, fictional)."""

# product phrases -> category (5 languages + Hinglish)
ITEM_PHRASES = [
    ("prestige cooker 5 litre", "pressure_cooker"), ("हॉकिन्स कुकर", "pressure_cooker"), ("குக்கர் 3 லிட்டர்", "pressure_cooker"),
    ("bajaj steam iron", "electric_iron"), ("इस्त्री नवीन", "electric_iron"), ("iron box philips", "electric_iron"),
    ("usha ceiling fan 1200mm", "ceiling_fan"), ("पंखा उषा वाला", "ceiling_fan"), ("மின்விசிறி", "ceiling_fan"), ("પંખો હવેલ્સ", "ceiling_fan"),
    ("mixer grinder 750 watt", "mixer_grinder"), ("मिक्सी", "mixer_grinder"), ("மிக்ஸி ப்ரீத்தி", "mixer_grinder"),
    ("LG double door fridge", "refrigerator"), ("फ्रिज", "refrigerator"), ("રેફ્રિજરેટર ગોદરેજ", "refrigerator"),
    ("front load washing machine", "washing_machine"), ("वॉशिंग मशीन", "washing_machine"), ("துணி துவைக்கும் இயந்திரம்", "washing_machine"),
    ("1.5 ton split ac", "air_conditioner"), ("एसी लगवाया", "air_conditioner"),
    ("43 inch smart tv", "television"), ("टीवी सोनी", "television"),
    ("redmi phone", "smartphone"), ("नया मोबाइल", "smartphone"), ("ஐபோன்", "smartphone"),
    ("hp laptop", "laptop"), ("लॅपटॉप", "laptop"),
    ("electric kettle", "kettle"), ("चाय की केतली इलेक्ट्रिक", "kettle"),
    ("ro water purifier", "water_purifier"), ("पानी का फ़िल्टर", "water_purifier"),
    ("geyser 15 litre", "geyser"), ("गीज़र", "geyser"),
    ("kitchen chimney", "chimney"), ("induction stove", "induction"), ("microwave", "microwave"),
    ("led bulb 9w pack of 4", "led_bulb"), ("spike guard", "extension_board"), ("beard trimmer", "trimmer"),
    ("boat earbuds", "earphones"), ("power bank", "power_bank"), ("jio router", "router"), ("sleepwell mattress", "mattress"),
    ("गद्दा", "mattress"), ("office chair", "chair"), ("activa scooter", "scooter"), ("स्कूटी", "scooter"),
    ("fitness band", "watch"), ("vacuum cleaner", "vacuum"), ("nonstick tawa kadhai set", "cookware"), ("trolley bag", "luggage"),
]

# search questions -> any of these ids counts as correct
#   items: i_<msgid> ; recurring: merchant name ; messages: message id ; coupons: merchant name (prefixed c:)
SEARCH = [
    ("Mere laptop ki warranty kab khatam hogi?", ["item:laptop"]),
    ("मेरे लैपटॉप की वारंटी", ["item:laptop"]),
    ("When does my washing machine warranty end", ["item:washing_machine"]),
    ("वॉशिंग मशीन की वारंटी", ["item:washing_machine"]),
    ("माझ्या फ्रिजची पावती", ["item:refrigerator"]),
    ("fridge ka bill dikhao", ["item:refrigerator"]),
    ("ફ્રિજનું બિલ", ["item:refrigerator"]),
    ("phone invoice", ["item:smartphone"]),
    ("मोबाइल कब खरीदा", ["item:smartphone"]),
    ("AC warranty", ["item:air_conditioner"]),
    ("एसी की गारंटी", ["item:air_conditioner"]),
    ("purifier filter", ["item:water_purifier"]),
    ("kettle return", ["item:kettle"]),
    ("car insurance", ["msg:renewal_notice:Kaveri General Insurance"]),
    ("எனது வாகன காப்பீடு எங்கே?", ["msg:renewal_notice:Kaveri General Insurance"]),
    ("गाडीचा विमा", ["msg:renewal_notice:Kaveri General Insurance"]),
    ("health policy renewal", ["rec:Suraksha Health", "msg:renewal_notice:Suraksha Health"]),
    ("स्वास्थ्य बीमा कब रिन्यू होगा", ["rec:Suraksha Health", "msg:renewal_notice:Suraksha Health"]),
    ("netflix kitna hai", ["rec:Netflix"]),
    ("नेटफ्लिक्स", ["rec:Netflix"]),
    ("electricity bill", ["rec:MSEDCL"]),
    ("बिजली का बिल", ["rec:MSEDCL"]),
    ("வீட்டு மின் கட்டணம்", ["rec:MSEDCL"]),
    ("internet plan", ["rec:Jio Fiber"]),
    ("car loan EMI", ["rec:Car loan"]),
    ("गाडीचा हप्ता", ["rec:Car loan"]),
    ("music subscription", ["rec:Spotify"]),
    ("myntra gift card", ["coupon:Myntra"]),
    ("swiggy coupon", ["coupon:Swiggy"]),
    ("खाना ऑर्डर पर छूट", ["coupon:Swiggy", "coupon:Zomato"]),
    ("amazon gift card balance", ["coupon:Amazon.in", "coupon:Amazon Pay"]),
    ("movie voucher", ["coupon:BookMyShow"]),
]

# problem -> manual section key "category|index"
PROBLEMS = [
    ("mixer chalte chalte band ho jata hai", "mixer_grinder|0"), ("मिक्सर बीच में बंद हो जाता है", "mixer_grinder|0"),
    ("mixer jar se paani leak", "mixer_grinder|1"), ("मिक्सर से जलने की बदबू", "mixer_grinder|2"),
    ("fridge thanda nahi kar raha", "refrigerator|1"), ("फ्रिज ठंडा नहीं हो रहा", "refrigerator|1"), ("குளிர்சாதன பெட்டி குளிரவில்லை", "refrigerator|1"),
    ("fridge ke neeche paani", "refrigerator|2"), ("fridge makes loud noise", "refrigerator|3"),
    ("washing machine not draining water", "washing_machine|1"), ("வாஷிங் மெஷின் தண்ணீர் வெளியேறவில்லை", "washing_machine|1"),
    ("वॉशिंग मशीन पाणी काढत नाही", "washing_machine|1"), ("drum ghoom nahi raha", "washing_machine|2"), ("machine bahut hil rahi hai", "washing_machine|3"),
    ("AC thanda nahi kar raha", "air_conditioner|1"), ("एसी से पानी टपक रहा है", "air_conditioner|2"),
    ("pankha dheere chal raha hai aur awaaz", "ceiling_fan|1"), ("fan wobbling", "ceiling_fan|2"),
    ("iron garam nahi ho rahi", "electric_iron|0"), ("इस्त्री गरम होत नाही", "electric_iron|0"),
    ("kettle switches off before boiling", "kettle|0"), ("RO ka paani kadwa lag raha", "water_purifier|0"),
    ("geyser se garam paani nahi", "geyser|0"), ("TV me awaaz hai par picture nahi", "television|1"),
    ("phone ki battery jaldi khatam", "smartphone|0"), ("phone charge nahi ho raha", "smartphone|1"),
    ("laptop bahut garam ho raha", "laptop|0"), ("ac kaam nahi kar raha", "air_conditioner|1"), ("fridge band ho gaya", "refrigerator|0"),
    ("TV chal hi nahi raha", "television|0"), ("पंखा नहीं चल रहा", "ceiling_fan|0"), ("cooker ke dhakkan se steam leak", "pressure_cooker|0"),
]

# rule sentences -> template and expected params
RULES = [
    ("Remind me a week before any warranty over 10000 ends", "warranty_before", {"days": 7, "amount": 10000}),
    ("warranty khatam hone se 3 din pehle batao", "warranty_before", {"days": 3}),
    ("वारंटी खत्म होने से 5 दिन पहले याद दिलाओ", "warranty_before", {"days": 5}),
    ("500 se upar wale subscription ka price badhe to batao", "price_rise", {"amount": 500}),
    ("tell me when any subscription price goes up", "price_rise", {}),
    ("सदस्यता महंगी हो तो बताओ", "price_rise", {}),
    ("remind me 2 days before bills are due", "bill_before", {"days": 2}),
    ("बिल की आखिरी तारीख से एक दिन पहले बताओ", "bill_before", {"days": 1}),
    ("gift card expire hone se pehle batao", "coupon_before", {}),
    ("remind me 4 days before any coupon expires", "coupon_before", {"days": 4}),
    ("EMI se 3 din pehle yaad dilana", "emi_before", {"days": 3}),
    ("remind me before my loan instalment", "emi_before", {}),
    ("tell me whenever I spend more than 5000", "big_purchase", {"amount": 5000}),
    ("10000 se zyada kharcha ho to batao", "big_purchase", {"amount": 10000}),
    ("free trial khatam hone se pehle batao", "trial_before", {}),
    ("remind me 1 day before a trial ends", "trial_before", {"days": 1}),
]

# (date, automation code, words that must appear in the alert title)
STORIES = [
    ("2026-12-17", "W3", "Washing machine"), ("2026-12-17", "G2", "Myntra"), ("2026-12-17", "W10", "purifier"),
    ("2026-12-17", "W11", "twice"), ("2026-12-17", "G5", "Zomato"), ("2026-12-17", "S6", "Suraksha"),
    ("2026-12-18", "S4", "YouTube Music"), ("2026-12-18", "S7", "Jio"), ("2026-12-20", "W4", "kettle"),
    ("2026-12-28", "S3", "Netflix"), ("2027-01-01", "E1", "EMI"), ("2026-12-17", "S5", "music"),
    ("2026-12-17", "W5", "air conditioner"),
]

# development questions in more languages (used for tuning; the held-out set in holdout.py is not)
SEARCH_DEV_MULTI = [
    ("ল্যাপটপ", ["item:laptop"]), ("গ্যাস বিল", ["rec:MNGL"]), ("ইন্টারনেট বিল", ["rec:Jio Fiber"]), ("গাড়ির ঋণ কিস্তি", ["rec:Car loan"]),
    ("স্বাস্থ্য বীমা", ["rec:Suraksha Health", "msg:renewal_notice:Suraksha Health"]), ("টিভির ওয়ারেন্টি", ["item:television"]),
    ("ఫ్రిజ్ వారంటీ", ["item:refrigerator"]), ("నెట్‌ఫ్లిక్స్", ["rec:Netflix"]), ("స్విగ్గీ కూపన్", ["coupon:Swiggy"]),
    ("ఆరోగ్య బీమా", ["rec:Suraksha Health", "msg:renewal_notice:Suraksha Health"]), ("వాషింగ్ మెషిన్", ["item:washing_machine"]), ("నా ఫోన్", ["item:smartphone"]),
    ("ಫ್ರಿಜ್ ಬಿಲ್", ["item:refrigerator"]), ("ಗ್ಯಾಸ್ ಬಿಲ್", ["rec:MNGL"]), ("ನೆಟ್‌ಫ್ಲಿಕ್ಸ್", ["rec:Netflix"]), ("ಕಾರು ವಿಮೆ", ["msg:renewal_notice:Kaveri General Insurance"]),
    ("ನನ್ನ ಮೊಬೈಲ್", ["item:smartphone"]), ("ಕಾರು ಸಾಲ", ["rec:Car loan"]),
    ("انٹرنیٹ کا بل", ["rec:Jio Fiber"]), ("گیس کا بل", ["rec:MNGL"]), ("واشنگ مشین", ["item:washing_machine"]), ("صحت بیمہ", ["rec:Suraksha Health", "msg:renewal_notice:Suraksha Health"]),
    ("سوئگی کوپن", ["coupon:Swiggy"]), ("ٹی وی کی وارنٹی", ["item:television"]),
    ("music subscription", ["rec:Spotify"]), ("medicine discount coupon", ["coupon:Apollo Pharmacy"]), ("myntra", ["coupon:Myntra"]),
    ("free trial ending", ["msg:trial_started:YouTube Music"]), ("google storage", ["rec:Google One"]), ("postpaid mobile bill", ["rec:Airtel postpaid"]),
]
