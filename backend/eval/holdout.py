"""HELD-OUT search test set. Written before any tuning in this round and never used to tune.

Each entry: (question, question language, targets). A result counts as correct if it matches any target:
  item:<category>   rec:<merchant>   coupon:<merchant> (or coupon:* for any coupon)   msg:<type>:<merchant>
The language of the document each target comes from is in DOC_LANG, for the language-pair table.
"""

HOLDOUT = [
    # Bengali
    ("আমার ল্যাপটপের ওয়ারেন্টি কবে শেষ হবে", "bn", ["item:laptop"]),
    ("ফ্রিজের বিল দেখাও", "bn", ["item:refrigerator"]),
    ("বিদ্যুতের বিল", "bn", ["rec:MSEDCL"]),
    ("নেটফ্লিক্স কত টাকা", "bn", ["rec:Netflix"]),
    ("গাড়ির বীমা", "bn", ["msg:renewal_notice:Kaveri General Insurance"]),
    ("সুইগি কুপন", "bn", ["coupon:Swiggy"]),
    ("ওয়াশিং মেশিন", "bn", ["item:washing_machine"]),
    ("আমার মোবাইল ফোন", "bn", ["item:smartphone"]),
    # Telugu
    ("నా ల్యాప్‌టాప్ వారంటీ ఎప్పుడు ముగుస్తుంది", "te", ["item:laptop"]),
    ("ఫ్రిజ్ బిల్లు", "te", ["item:refrigerator"]),
    ("కరెంట్ బిల్లు", "te", ["rec:MSEDCL"]),
    ("గ్యాస్ బిల్లు", "te", ["rec:MNGL"]),
    ("కారు ఇన్సూరెన్స్", "te", ["msg:renewal_notice:Kaveri General Insurance"]),
    ("మింత్రా గిఫ్ట్ కార్డ్", "te", ["coupon:Myntra"]),
    ("ఏసీ వారంటీ", "te", ["item:air_conditioner"]),
    ("కారు లోన్ ఈఎంఐ", "te", ["rec:Car loan"]),
    # Kannada
    ("ನನ್ನ ಲ್ಯಾಪ್‌ಟಾಪ್ ವಾರಂಟಿ", "kn", ["item:laptop"]),
    ("ವಾಷಿಂಗ್ ಮೆಷಿನ್ ವಾರಂಟಿ", "kn", ["item:washing_machine"]),
    ("ವಿದ್ಯುತ್ ಬಿಲ್", "kn", ["rec:MSEDCL"]),
    ("ಇಂಟರ್ನೆಟ್ ಬಿಲ್", "kn", ["rec:Jio Fiber"]),
    ("ಆರೋಗ್ಯ ವಿಮೆ ನವೀಕರಣ", "kn", ["rec:Suraksha Health", "msg:renewal_notice:Suraksha Health"]),
    ("ಸ್ವಿಗ್ಗಿ ಕೂಪನ್", "kn", ["coupon:Swiggy"]),
    ("ಟಿವಿ", "kn", ["item:television"]),
    ("ನೀರಿನ ಶುದ್ಧೀಕರಣ ಯಂತ್ರ", "kn", ["item:water_purifier"]),
    # Urdu
    ("میرے لیپ ٹاپ کی وارنٹی کب ختم ہوگی", "ur", ["item:laptop"]),
    ("فرج کا بل", "ur", ["item:refrigerator"]),
    ("بجلی کا بل", "ur", ["rec:MSEDCL"]),
    ("گاڑی کا بیمہ", "ur", ["msg:renewal_notice:Kaveri General Insurance"]),
    ("نیٹ فلکس", "ur", ["rec:Netflix"]),
    ("کوپن دکھائیں", "ur", ["coupon:*"]),
    ("میرا موبائل", "ur", ["item:smartphone"]),
    ("گاڑی کی قسط", "ur", ["rec:Car loan"]),
    # Hindi
    ("फ्रिज की वारंटी कब तक है", "hi", ["item:refrigerator"]),
    ("मिक्सर का बिल", "hi", ["item:mixer_grinder"]),
    ("गैस का बिल कितना है", "hi", ["rec:MNGL"]),
    ("स्पॉटिफाई", "hi", ["rec:Spotify"]),
    ("मूवी टिकट वाउचर", "hi", ["coupon:BookMyShow"]),
    ("दवाई पर छूट", "hi", ["coupon:Apollo Pharmacy"]),
    # Tamil
    ("லேப்டாப் வாரண்டி", "ta", ["item:laptop"]),
    ("மின்சார கட்டணம்", "ta", ["rec:MSEDCL"]),
    ("நெட்ஃபிளிக்ஸ் சந்தா", "ta", ["rec:Netflix"]),
    ("கார் கடன்", "ta", ["rec:Car loan"]),
    ("ஏசி", "ta", ["item:air_conditioner"]),
    # Marathi
    ("माझ्या टीव्हीची वॉरंटी", "mr", ["item:television"]),
    ("गॅस बिल", "mr", ["rec:MNGL"]),
    ("इंटरनेट बिल", "mr", ["rec:Jio Fiber"]),
    ("आरोग्य विमा", "mr", ["rec:Suraksha Health", "msg:renewal_notice:Suraksha Health"]),
    # Gujarati
    ("મારા લેપટોપની વોરંટી", "gu", ["item:laptop"]),
    ("ગેસ બિલ", "gu", ["rec:MNGL"]),
    ("ગાડીનો વીમો", "gu", ["msg:renewal_notice:Kaveri General Insurance"]),
    ("સ્વિગી કૂપન", "gu", ["coupon:Swiggy"]),
    # English
    ("when is my car insurance due", "en", ["msg:renewal_notice:Kaveri General Insurance"]),
    ("music app trial", "en", ["msg:trial_started:YouTube Music"]),
    ("cloud storage subscription", "en", ["rec:Google One"]),
    ("amazon gift card", "en", ["coupon:Amazon Pay"]),
    ("phone bill", "en", ["rec:Airtel postpaid"]),
    ("water purifier filter", "en", ["item:water_purifier"]),
    ("kettle return window", "en", ["item:kettle"]),
    # Hinglish
    ("bijli ka bill kitna aaya", "hinglish", ["rec:MSEDCL"]),
    ("fridge kab kharida tha", "hinglish", ["item:refrigerator"]),
    ("internet ka bill", "hinglish", ["rec:Jio Fiber"]),
    ("gaadi ka loan", "hinglish", ["rec:Car loan"]),
    ("coupon hai kya swiggy ka", "hinglish", ["coupon:Swiggy"]),
]

# language of the original document behind each target (for the question-language × document-language table)
DOC_LANG = {
    "item:refrigerator": "gu", "item:mixer_grinder": "hi", "msg:renewal_notice:Kaveri General Insurance": "ta",
    "rec:MSEDCL": "mr", "rec:Suraksha Health": "hi", "msg:renewal_notice:Suraksha Health": "hi",
}
