"""Fixed example texts ("prototypes") that Param 2 compares against.

Every label below has example phrases in several languages. At startup each
example is embedded once (purpose ``proto_*``) and cached. Nothing here is
generated at run time, and no other model is involved.
"""

# ---------------------------------------------------------------- message types
MSG_TYPES = {
    "purchase": [
        "Rs 1,249 debited from your account at a shop for a purchase",
        "You have spent Rs 2,499 on your credit card at a store",
        "Paid Rs 899 to a merchant via UPI",
        "Your order has been placed. Order total Rs 3,299",
        "Payment successful for your order",
        "आपके खाते से दुकान पर ₹1,249 की खरीदारी के लिए राशि डेबिट हुई",
        "₹899 UPI से व्यापारी को भुगतान किया गया",
        "Aapke card se ₹2,499 ki kharidari hui",
        "तुमच्या खात्यातून दुकानात ₹1,249 खरेदीसाठी वजा झाले",
        "உங்கள் கணக்கிலிருந்து கடையில் ₹1,249 வாங்குதலுக்கு பற்று வைக்கப்பட்டது",
        "તમારા ખાતામાંથી દુકાન પર ₹1,249 ની ખરીદી માટે રકમ કપાઈ",
        "Thank you for shopping with us. Invoice attached",
        "Rs 2,310 debited from A/c XX1111 on 03-05-26 at BIG BASKET. Avl Bal Rs [BALANCE]",
        "Rs 640 debited from A/c XX1111 on 09-04-26 at NETMEDS",
        "You have spent Rs 299 on your Card XX2222 at APPLE MEDIA SERVICES on 01-04-26",
        "You have spent Rs 2,499 on your Card XX9012 at a store",
        "आपके खाते XX1111 से 03-05-26 को स्टोर पर ₹750 डेबिट हुए। उपलब्ध शेष [BALANCE]",
        "तुमच्या खाते XX1111 मधून 04-05-26 रोजी दुकान येथे ₹980 वजा झाले",
        "Dear Anil, thank you for your purchase. Order date: 12 Dec 2026. Item: electric kettle. Order total: ₹1,199. Warranty: 1 year",
        "Your order is confirmed. Product: laptop. Order total ₹62,990. Warranty 2 years",
        "Thank you for buying your new car. On-road price ₹15,40,000. Warranty 3 years",
        "प्रिय अनिल जी, खरीदारी के लिए धन्यवाद। ऑर्डर की तारीख, वस्तु: मिक्सर, कुल राशि ₹3,299, वारंटी 2 वर्ष",
        "પ્રિય અનિલભાઈ, ખરીદી બદલ આભાર. બિલ નં., વસ્તુ: રેફ્રિજરેટર, કુલ રકમ ₹28,500, વોરંટી 1 વર્ષ",
        "Your invoice for the purchase is attached. Bill no. 20931, total amount",
    ],
    "subscription": [
        "Your subscription has been renewed. Rs 649 charged for this month",
        "Monthly plan payment of Rs 119 received. Thank you for being a member",
        "Autopay of Rs 399 for your monthly plan was successful",
        "Your membership renews every month",
        "Your health policy is renewed. Premium paid: ₹14,400. Cover till next year",
        "Payment received for your annual plan renewal. Thank you",
        "आपकी मासिक सदस्यता का ₹649 का भुगतान सफल रहा",
        "Mahine ka subscription ₹119 auto-renew ho gaya",
        "तुमची मासिक सदस्यता ₹649 ने नूतनीकृत झाली",
        "உங்கள் மாதாந்திர சந்தா ₹649 புதுப்பிக்கப்பட்டது",
    ],
    "emi": [
        "EMI of Rs 14,250 for your loan has been debited",
        "Your loan instalment of Rs 14,250 is due on 5th",
        "EMI 22 of 60 paid successfully for your car loan",
        "आपके लोन की ₹14,250 की EMI कट गई है",
        "Loan ki kist ₹14,250 debit ho gayi",
        "तुमच्या कर्जाचा ₹14,250 चा हप्ता भरला गेला",
        "உங்கள் கடன் தவணை ₹14,250 செலுத்தப்பட்டது",
    ],
    "bill": [
        "Your electricity bill of Rs 1,240 is due on 19 Dec",
        "Bill generated for your connection. Amount due Rs 1,240",
        "Your gas bill is ready. Please pay by the due date",
        "आपका बिजली बिल ₹1,240 है, अंतिम तिथि 19 दिसंबर",
        "तुमचे वीज बिल ₹1,240 आहे, देय तारीख 19 डिसेंबर",
        "உங்கள் மின் கட்டணம் ₹1,240, கடைசி தேதி 19 டிசம்பர்",
        "તમારું વીજળી બિલ ₹1,240 છે, છેલ્લી તારીખ 19 ડિસેમ્બર",
    ],
    "refund": [
        "Refund of Rs 499 has been credited to your account",
        "Your return has been processed and money refunded",
        "₹499 का रिफंड आपके खाते में जमा हो गया",
        "Paisa wapas aa gaya, refund credited",
    ],
    "autopay_failed": [
        "Your autopay mandate failed due to insufficient balance",
        "Payment of Rs 399 could not be processed. Mandate failed",
        "Auto-debit unsuccessful. Please pay manually to avoid disconnection",
        "अपर्याप्त शेष राशि के कारण आपका ऑटोपे विफल हो गया",
        "Autopay fail ho gaya, balance kam tha",
        "अपुऱ्या शिल्लक रकमेमुळे ऑटोपे अयशस्वी झाले",
        "போதுமான இருப்பு இல்லாததால் தானியங்கி கட்டணம் தோல்வியடைந்தது",
    ],
    "trial_started": [
        "Your free trial has started. You will be charged after 30 days unless you cancel",
        "Welcome! Enjoy 1 month free, then Rs 1,499 per year",
        "आपका मुफ़्त ट्रायल शुरू हो गया है, 30 दिन बाद शुल्क लगेगा",
        "Free trial shuru, 30 din baad paise katenge",
    ],
    "renewal_notice": [
        "Your policy is due for renewal next month. Renew now to stay covered",
        "Your policy renewal is due on 12 January. Please pay the premium before the due date",
        "Your annual membership will renew on 12 Jan for Rs 1,499",
        "Reminder: your yearly plan renews soon",
        "आपकी पॉलिसी अगले महीने नवीनीकरण के लिए देय है",
        "तुमची पॉलिसी पुढील महिन्यात नूतनीकरणासाठी देय आहे",
        "உங்கள் பாலிசி அடுத்த மாதம் புதுப்பிக்கப்பட வேண்டும்",
    ],
    "warranty_registered": [
        "Your product has been registered. Warranty valid till next year",
        "Thank you for registering your appliance. Extended warranty activated",
        "आपके उत्पाद की वारंटी पंजीकृत हो गई है",
    ],
    "order_shipped": [
        "Your order has been shipped and will be delivered tomorrow",
        "Shipped: your package is on the way. Track your shipment",
        "Delivered: your item was delivered today",
        "Out for delivery: your package arrives today",
        "आपका ऑर्डर भेज दिया गया है",
        "Aapka order deliver ho gaya",
    ],
    "coupon": [
        "Here is your gift card worth Rs 1,000. Valid till 24 Dec",
        "You have won a coupon: flat Rs 150 off on your next order",
        "Use this voucher to get 20% off. Expires soon",
        "Cashback of Rs 50 credited as a voucher",
        "आपको ₹150 का कूपन मिला है, अगले ऑर्डर पर छूट",
        "Aapke liye ₹150 off coupon, is hafte tak valid",
        "तुम्हाला ₹1,000 चे गिफ्ट कार्ड मिळाले आहे",
        "உங்களுக்கு ₹1,000 பரிசு அட்டை கிடைத்துள்ளது",
    ],
    "giftcard_used": [
        "Rs 650 has been used from your gift card balance. Remaining balance Rs 1,350",
        "Gift card redeemed on your order",
        "आपके गिफ्ट कार्ड से ₹650 इस्तेमाल हुए",
    ],
    "other": [
        "Get 50% off on all items this weekend. Shop now",
        "Your account statement is ready to view",
        "Thank you for contacting customer care",
        "Upgrade your plan today and enjoy more benefits",
        "इस सेल में भारी छूट, अभी खरीदें",
        "Your KYC is updated successfully",
        "Pre-approved personal loan offer waiting for you. Apply now",
        "Get an instant loan at low interest. Apply today",
        "Your monthly account statement is ready to view in net banking",
    ],
}

# ---------------------------------------------------------------- durable vs everyday
DURABLE = [
    "bought an appliance for the home", "purchased an electronic gadget", "new phone purchase",
    "bought furniture", "electric iron purchase", "ceiling fan bought", "kitchen appliance purchase",
    "मिक्सर ग्राइंडर खरीदा", "Naya fridge liya", "नवीन टीव्ही घेतला", "புதிய வாஷிங் மெஷின் வாங்கினேன்",
    "electronics store purchase", "hardware store tool purchase",
]
EVERYDAY = [
    "groceries from the supermarket", "vegetables and fruits", "petrol pump fuel",
    "food delivery order", "restaurant bill", "medicines from the pharmacy", "milk and bread",
    "auto rickshaw ride", "cab ride", "movie tickets", "किराने का सामान", "Sabzi wala",
    "दूध आणि भाजी", "மளிகை சாமான்கள்", "petrol bharwaya", "Swiggy food order", "Zomato dinner",
]

# ---------------------------------------------------------------- shop types
SHOP_TYPES = {
    "electronics": ["electronics store", "mobile and gadget shop", "digital store", "Croma Reliance Digital", "इलेक्ट्रॉनिक्स की दुकान"],
    "appliances": ["home appliances store", "kitchen appliances shop", "white goods dealer", "होम अप्लायंसेज"],
    "hardware": ["hardware store", "electricals and hardware shop", "tools and electricals", "हार्डवेयर की दुकान", "Shree Hardware and Electricals"],
    "kitchen": ["kitchenware and utensils store", "steel utensils shop", "बर्तन की दुकान"],
    "furniture": ["furniture store", "mattress and furniture shop", "फर्नीचर की दुकान"],
    "online": ["online marketplace", "e-commerce website", "Amazon Flipkart online shopping"],
    "grocery": ["grocery store", "supermarket", "kirana store", "किराना दुकान", "Big Bazaar DMart"],
    "pharmacy": ["pharmacy", "medical store", "chemist", "दवा की दुकान"],
    "fuel": ["petrol pump", "fuel station", "पेट्रोल पंप"],
    "food": ["restaurant", "food delivery", "cafe", "Swiggy Zomato"],
    "fashion": ["clothing store", "fashion and apparel", "Myntra fashion", "कपड़ों की दुकान"],
    "auto": ["two wheeler showroom", "car dealer", "vehicle showroom"],
}

# ---------------------------------------------------------------- product categories
# id, English name, Hindi name, examples, typical warranty months (labelled "typical"),
# care schedule [(task, every_days)], shop types, (min, max) price in rupees
_C = [
    ("refrigerator", "Refrigerator", "फ्रिज", ["fridge", "refrigerator double door", "फ्रिज", "फ्रीज", "குளிர்சாதன பெட்டி", "રેફ્રિજરેટર", "Godrej fridge 260 L"], 12, [], ["electronics", "appliances", "online"], (12000, 90000)),
    ("washing_machine", "Washing machine", "वॉशिंग मशीन", ["washing machine front load", "washer 7 kg", "वॉशिंग मशीन", "வாஷிங் மெஷின்", "LG washing machine"], 24, [("Clean the drum and filter", 30)], ["electronics", "appliances", "online"], (12000, 60000)),
    ("air_conditioner", "Air conditioner", "एसी", ["air conditioner split AC 1.5 ton", "AC", "एसी", "ஏசி", "inverter AC"], 12, [("AC service before summer", 180)], ["electronics", "appliances", "online"], (25000, 70000)),
    ("television", "Television", "टीवी", ["LED TV 43 inch", "smart television", "टीवी", "दूरचित्रवाणी", "தொலைக்காட்சி"], 12, [], ["electronics", "online"], (12000, 150000)),
    ("smartphone", "Smartphone", "मोबाइल", ["mobile phone", "smartphone", "Samsung Galaxy phone", "iPhone", "मोबाइल फोन", "கைபேசி"], 12, [], ["electronics", "online"], (6000, 160000)),
    ("laptop", "Laptop", "लैपटॉप", ["laptop", "notebook computer", "Dell Inspiron laptop", "लैपटॉप", "மடிக்கணினி"], 12, [], ["electronics", "online"], (25000, 200000)),
    ("mixer_grinder", "Mixer grinder", "मिक्सर", ["mixer grinder", "mixie", "juicer mixer grinder 750W", "मिक्सर ग्राइंडर", "மிக்ஸி"], 24, [], ["appliances", "kitchen", "hardware", "online"], (1500, 8000)),
    ("pressure_cooker", "Pressure cooker", "प्रेशर कुकर", ["pressure cooker 5 litre", "Prestige cooker", "कुकर", "प्रेशर कुकर", "குக்கர்", "કૂકર"], 60, [("Replace the gasket", 365)], ["kitchen", "online", "appliances"], (900, 4000)),
    ("electric_iron", "Electric iron", "इस्त्री", ["electric iron", "steam iron", "dry iron box", "इस्त्री", "इस्तरी", "இஸ்திரி பெட்டி"], 24, [], ["hardware", "appliances", "online"], (600, 3500)),
    ("ceiling_fan", "Ceiling fan", "पंखा", ["ceiling fan 1200 mm", "fan", "पंखा", "पंखा उषा वाला", "மின்விசிறி", "પંખો"], 24, [("Clean the fan blades", 90)], ["hardware", "appliances", "online"], (1200, 6000)),
    ("kettle", "Electric kettle", "इलेक्ट्रिक केतली", ["electric kettle 1.5 L", "kettle", "केतली", "கெட்டில்"], 12, [("Descale the kettle", 90)], ["appliances", "kitchen", "online"], (500, 2500)),
    ("water_purifier", "Water purifier", "आरओ", ["water purifier RO UV", "RO filter", "aquaguard", "पानी का फ़िल्टर", "நீர் சுத்திகரிப்பான்"], 12, [("Change the purifier filter", 180)], ["appliances", "online"], (7000, 25000)),
    ("geyser", "Geyser", "गीज़र", ["water heater geyser 15 L", "geyser", "गीज़र", "கீசர்"], 24, [("Descale the geyser", 365)], ["hardware", "appliances", "online"], (4000, 15000)),
    ("chimney", "Kitchen chimney", "चिमनी", ["kitchen chimney", "auto clean chimney", "चिमनी"], 12, [("Clean the chimney filter", 90)], ["appliances", "kitchen", "online"], (7000, 30000)),
    ("induction", "Induction cooktop", "इंडक्शन", ["induction cooktop", "induction chulha", "इंडक्शन"], 12, [], ["appliances", "kitchen", "online"], (1500, 4000)),
    ("microwave", "Microwave oven", "माइक्रोवेव", ["microwave oven", "OTG oven", "माइक्रोवेव"], 12, [], ["appliances", "electronics", "online"], (5000, 20000)),
    ("led_bulb", "LED bulbs", "एलईडी बल्ब", ["LED bulb pack", "tube light", "बल्ब", "எல்இடி பல்ப்"], 12, [], ["hardware", "online"], (100, 1200)),
    ("extension_board", "Extension board", "एक्सटेंशन बोर्ड", ["extension board spike guard", "power strip", "एक्सटेंशन बोर्ड"], 12, [], ["hardware", "online"], (200, 1500)),
    ("trimmer", "Trimmer", "ट्रिमर", ["beard trimmer", "hair trimmer", "ट्रिमर"], 24, [], ["electronics", "online"], (800, 4000)),
    ("earphones", "Earphones", "ईयरफ़ोन", ["wireless earbuds", "bluetooth earphones", "headphones", "ईयरफ़ोन"], 12, [], ["electronics", "online"], (500, 25000)),
    ("power_bank", "Power bank", "पावर बैंक", ["power bank 20000 mAh", "पावर बैंक"], 6, [], ["electronics", "online"], (700, 3000)),
    ("router", "Wi-Fi router", "राउटर", ["wifi router", "broadband router", "राउटर"], 12, [], ["electronics", "online"], (1000, 8000)),
    ("mattress", "Mattress", "गद्दा", ["mattress queen size", "orthopaedic mattress", "गद्दा", "மெத்தை"], 60, [("Rotate the mattress", 90)], ["furniture", "online"], (6000, 40000)),
    ("chair", "Office chair", "कुर्सी", ["office chair", "study chair", "कुर्सी"], 12, [], ["furniture", "online"], (2500, 20000)),
    ("scooter", "Scooter", "स्कूटर", ["scooter", "two wheeler", "Activa", "स्कूटर"], 60, [("Scooter service", 120)], ["auto"], (70000, 150000)),
    ("car", "Car", "कार", ["car", "Hyundai Creta", "कार", "கார்"], 36, [("Car service", 180)], ["auto"], (400000, 3000000)),
    ("watch", "Smartwatch", "स्मार्टवॉच", ["smartwatch", "fitness band", "घड़ी"], 12, [], ["electronics", "online"], (1500, 40000)),
    ("vacuum", "Vacuum cleaner", "वैक्यूम क्लीनर", ["vacuum cleaner", "वैक्यूम क्लीनर"], 12, [("Empty and wash the vacuum filter", 30)], ["appliances", "online"], (3000, 20000)),
    ("cookware", "Cookware set", "बर्तन", ["non-stick cookware set", "kadhai tawa set", "बर्तन सेट"], 12, [], ["kitchen", "online"], (800, 6000)),
    ("luggage", "Luggage", "सूटकेस", ["suitcase trolley bag", "सूटकेस"], 36, [], ["fashion", "online"], (2000, 12000)),
]
CATEGORIES = [
    {"id": c[0], "name": c[1], "hi": c[2], "examples": c[3], "warranty_months": c[4],
     "care": c[5], "shops": c[6], "price": c[7]} for c in _C
]
CAT = {c["id"]: c for c in CATEGORIES}

# ---------------------------------------------------------------- service types (for merchants)
SERVICE_TYPES = {
    "video": ["video streaming", "Netflix", "Hotstar", "Prime Video", "OTT movies and shows", "नेटफ्लिक्स"],
    "music": ["music streaming", "Spotify", "YouTube Music", "Gaana", "songs app"],
    "cloud": ["cloud storage", "Google One", "iCloud storage", "backup storage"],
    "internet": ["broadband internet", "Jio Fiber", "Airtel Xstream fiber", "wifi plan"],
    "mobile": ["mobile postpaid plan", "Airtel postpaid", "Vi postpaid", "phone bill"],
    "electricity": ["electricity board bill", "MSEDCL", "power distribution company", "बिजली बिल"],
    "gas": ["piped gas", "MNGL", "gas connection", "गैस बिल"],
    "insurance": ["insurance premium", "health insurance", "LIC policy", "car insurance"],
    "loan": ["loan EMI", "bank loan", "car loan HDFC", "कर्ज हप्ता"],
    "food": ["food delivery", "Swiggy", "Zomato", "restaurant"],
    "fashion": ["clothing and fashion", "Myntra", "Ajio"],
    "shopping": ["online shopping", "Amazon", "Flipkart", "Amazon Pay"],
}

# ---------------------------------------------------------------- fields inside documents/emails
FIELDS = {
    "warranty": ["Warranty: 2 years", "Warranty period 24 months from date of purchase", "वारंटी: 2 वर्ष", "हमी कालावधी: २ वर्षे", "உத்தரவாதம்: 24 மாதங்கள்", "વોરંટી: 1 વર્ષ"],
    "return_window": ["Return window closes on 22 Dec", "Eligible for return within 10 days", "10 दिनों में वापसी", "Easy returns till 22 Dec"],
    "product": ["Item: Electric kettle 1.5 L", "Product: Dell Inspiron 14 laptop", "Description: Steam iron 1600W", "वस्तु: मिक्सर ग्राइंडर", "Qty 1 Washing machine 7 kg", "Vehicle: Maruti Swift VXI petrol", "Model: Bosch dishwasher"],
    "valid_till": ["Valid till 24 Dec 2026", "Expires on 31 Dec", "Use before 20 December", "वैधता 24 दिसंबर तक", "Valid until"],
    "valid_on": ["Valid on Myntra app and website", "Applicable on Swiggy orders", "Redeemable on Amazon", "इस पर मान्य: Swiggy"],
    "min_order": ["Minimum order value Rs 499", "Min. order ₹299", "न्यूनतम ऑर्डर ₹499"],
    "trial_end": ["Your trial ends on 19 Dec", "Free for 30 days, then Rs 1,499", "ट्रायल 19 दिसंबर को समाप्त"],
    "balance": ["Remaining balance Rs 1,350", "Available gift card balance ₹1,350", "शेष राशि ₹1,350"],
}

# ---------------------------------------------------------------- search intents and time phrases
INTENTS = {
    "warranty": ["when does my warranty expire", "mere laptop ki warranty kab khatam hogi", "वारंटी कब तक है", "माझ्या फ्रिजची वॉरंटी कधी संपते", "என் வாரண்டி எப்போது முடியும்", "warranties ending soon"],
    "payments": ["which payments are due", "agle mahine kitne automatic payments hain", "मेरे बिल कब भरने हैं", "पुढच्या महिन्याचे पेमेंट", "அடுத்த மாத கட்டணங்கள்", "how much am I paying every month", "show my subscriptions"],
    "coupons": ["do I have any coupons", "mere paas koi gift card hai", "कूपन दिखाओ", "माझे गिफ्ट कार्ड", "என் கூப்பன்கள்", "khana order", "food delivery discount"],
    "repair": ["my fridge is not cooling", "mixer chalte chalte band ho jata hai", "पंखा आवाज़ कर रहा है", "वॉशिंग मशीन पाणी काढत नाही", "வாஷிங் மெஷின் தண்ணீர் வெளியேறவில்லை", "something is broken"],
    "emi": ["how much EMI do I pay", "loan ki kist kab hai", "मेरी EMI", "car loan interest", "EMI", "my loan", "car loan EMI", "गाडीचा हप्ता", "கடன் தவணை", "हप्ता कधी आहे"],
    "find": ["find my invoice", "show the bill for my phone", "where is my insurance policy", "मेरा बिल ढूंढो", "माझी पावती दाखवा", "என் ரசீதைக் காட்டு",
             "my mobile", "मेरा मोबाइल", "car insurance", "கார் காப்பீடு", "गाडीचा विमा", "electricity bill", "gas bill", "netflix", "my phone", "washing machine"],
}
TIME_PHRASES = {
    "this_week": ["this week", "is hafte", "इस हफ्ते", "या आठवड्यात", "இந்த வாரம்", "આ અઠવાડિયે"],
    "next_week": ["next week", "agle hafte", "अगले हफ्ते", "पुढच्या आठवड्यात", "அடுத்த வாரம்"],
    "this_month": ["this month", "is mahine", "इस महीने", "या महिन्यात", "இந்த மாதம்", "આ મહિને"],
    "next_month": ["next month", "agle mahine", "अगले महीने", "पुढच्या महिन्यात", "அடுத்த மாதம்", "આવતા મહિને"],
    "none": ["my laptop", "show all", "everything", "सब दिखाओ"],
}

# ---------------------------------------------------------------- rule templates (U1)
RULE_TEMPLATES = {
    "warranty_before": {
        "label": "Remind me {days} days before any warranty ends{amount_txt}",
        "examples": ["remind me a week before any warranty over 10000 ends", "warranty khatam hone se 3 din pehle batao", "वारंटी खत्म होने से पहले याद दिलाओ", "वॉरंटी संपण्याआधी आठवण करून दे", "உத்தரவாதம் முடிவதற்கு முன் நினைவூட்டு"],
        "defaults": {"days": 7, "amount": 0}},
    "price_rise": {
        "label": "Tell me when a subscription{amount_txt} goes up in price",
        "examples": ["tell me if a subscription over 500 increases its price", "500 se upar wale subscription ka price badhe to batao", "सदस्यता का दाम बढ़े तो बताओ", "சந்தா விலை உயர்ந்தால் சொல்லு"],
        "defaults": {"amount": 0}},
    "bill_before": {
        "label": "Remind me {days} days before every bill is due",
        "examples": ["remind me 2 days before my bills are due", "bill bharne se pehle yaad dilana", "बिल की आखिरी तारीख से पहले याद दिलाओ", "बिल भरण्याआधी आठवण कर"],
        "defaults": {"days": 2}},
    "coupon_before": {
        "label": "Remind me {days} days before a coupon or gift card expires",
        "examples": ["remind me 3 days before any coupon expires", "gift card expire hone se pehle batao", "कूपन खत्म होने से पहले बताओ", "கூப்பன் காலாவதியாகும் முன் சொல்லு"],
        "defaults": {"days": 3}},
    "emi_before": {
        "label": "Remind me {days} days before every EMI",
        "examples": ["remind me 5 days before my EMI", "EMI se pehle yaad dila dena", "हप्त्याआधी आठवण करून दे"],
        "defaults": {"days": 5}},
    "big_purchase": {
        "label": "Tell me about every purchase over ₹{amount}",
        "examples": ["tell me whenever I spend more than 5000", "5000 se zyada kharcha ho to batao", "₹5000 से ज़्यादा खर्च हो तो बताओ"],
        "defaults": {"amount": 5000}},
    "trial_before": {
        "label": "Remind me {days} days before a free trial ends",
        "examples": ["remind me before free trials end", "trial khatam hone se pehle batao", "ट्रायल खत्म होने से पहले बताओ"],
        "defaults": {"days": 2}},
}

# ---------------------------------------------------------------- repair: manual / FAQ sections (general advice)
MANUALS = {
    "refrigerator": [
        ("Not working at all", "Fridge completely dead: no light, no sound, it does not switch on at all. Check the plug, socket and stabiliser, and wait 5 minutes after a power cut before switching on."),
        ("Not cooling", "Refrigerator not cooling: check the thermostat is not on the lowest setting, keep 10 cm gap behind the fridge for air flow, do not overload, and clean the condenser coils at the back."),
        ("Water leaking", "Water collecting under or inside the fridge: the defrost drain may be blocked. Clear the drain hole with warm water and check the door seal closes fully."),
        ("Noisy", "Fridge making loud noise: make sure it stands level and is not touching the wall. Some humming is normal when the compressor runs."),
    ],
    "washing_machine": [
        ("Not starting", "Washing machine does not start or switch on at all: check the power and water tap, close the door firmly until it clicks, and restart the program."),
        ("Not draining", "Washing machine not draining water: clean the drain filter at the front bottom, check the drain hose is not bent or blocked, and run a drain-spin cycle."),
        ("Not spinning", "Drum not spinning: load may be unbalanced. Spread clothes evenly, do not overload, and check the lid or door is fully closed."),
        ("Vibrating", "Machine shaking or moving: remove transit bolts if new, level the legs, and balance the load."),
    ],
    "mixer_grinder": [
        ("Stops while running", "Mixer stops in the middle: the overload protector has tripped. Switch off, let the motor cool for 15 minutes, press the reset button under the base, and reduce the load."),
        ("Jar leaking", "Jar leaking from the bottom: replace the gasket ring and tighten the coupler."),
        ("Burning smell", "Burning smell from the mixer: the motor is overheating. Run it in short bursts with enough liquid and stop if the smell continues."),
    ],
    "air_conditioner": [
        ("Not turning on", "AC not working or does not switch on at all: check the remote batteries, the MCB switch and the stabiliser, then wait 3 minutes before switching on again."),
        ("Not cooling", "AC not cooling enough: clean the air filters, set the mode to Cool, close doors and windows, and check the outdoor unit is not blocked."),
        ("Water dripping indoors", "Water dripping from the indoor unit: the drain pipe may be blocked or the filters dirty. Clean the filters and call service to clear the drain."),
    ],
    "ceiling_fan": [
        ("Not running", "Fan not running at all: check the switch and regulator, and look for a loose wire at the ceiling. A weak capacitor can also stop it."),
        ("Slow or noisy", "Fan running slowly or making noise: the capacitor may be weak. Clean the blades, tighten screws, and get the capacitor checked."),
        ("Wobbling", "Fan wobbling: blades may be unbalanced or bent. Tighten blade screws and use a balancing kit."),
    ],
    "electric_iron": [
        ("Not heating", "Iron not heating: check the plug and socket, set the temperature dial above minimum, and wait for the indicator light. If still cold, the thermostat may need repair."),
        ("Sticking to clothes", "Iron sticking or leaving marks: clean the soleplate when cool and use the right temperature for the fabric."),
    ],
    "kettle": [
        ("Switches off early", "Kettle switches off before boiling: limescale is affecting the sensor. Descale with vinegar or lemon water."),
    ],
    "water_purifier": [
        ("Bad taste or smell", "Purified water tastes bad, bitter or salty, or smells: the filters are due for replacement. Change the filter and sanitise the tank."),
        ("Low flow", "Very little water from the purifier: check the input water pressure and the filter condition."),
    ],
    "geyser": [
        ("Not heating", "Geyser water not hot: check the thermostat setting and power supply. Heating element may need replacement if scaled."),
    ],
    "television": [
        ("Not turning on", "TV not working, does not switch on at all: check the power cable and socket, look for the standby light, and unplug for 1 minute to reset."),
        ("No picture", "TV has sound but no picture: check the input source and cables, then do a power reset by unplugging for 1 minute."),
        ("Remote not working", "TV remote not working: replace the batteries and remove anything blocking the sensor."),
    ],
    "smartphone": [
        ("Battery drains fast", "Phone battery draining quickly: reduce screen brightness, close background apps, and check battery usage in settings."),
        ("Not charging", "Phone not charging: try another cable and adapter and clean the charging port gently."),
    ],
    "laptop": [
        ("Overheating", "Laptop getting very hot: keep vents clear, use it on a hard surface, and get the fan cleaned."),
        ("Not turning on", "Laptop does not turn on: connect the charger, hold the power button for 30 seconds, then try again."),
    ],
    "pressure_cooker": [
        ("Steam leaking", "Cooker leaking steam from the lid: replace the gasket and clean the vent tube and safety valve."),
    ],
}

# ---------------------------------------------------------------- sample service centres (fictional, Pune and Chennai)
SERVICE_CENTRES = [
    {"name": "Brand-authorised appliance service, Kothrud (sample)", "city": "Pune", "kind": "authorised", "brands": ["LG", "Samsung", "Godrej", "Whirlpool"], "cats": ["refrigerator", "washing_machine", "air_conditioner", "microwave", "television"], "phone": "020-0000-0101"},
    {"name": "Brand-authorised electronics care, FC Road (sample)", "city": "Pune", "kind": "authorised", "brands": ["Dell", "Samsung", "Sony", "HP", "Apple"], "cats": ["laptop", "smartphone", "television", "earphones", "watch"], "phone": "020-0000-0102"},
    {"name": "Brand-authorised small appliances, Karve Road (sample)", "city": "Pune", "kind": "authorised", "brands": ["Prestige", "Bajaj", "Philips", "Usha", "Havells", "Kent"], "cats": ["mixer_grinder", "electric_iron", "kettle", "pressure_cooker", "ceiling_fan", "geyser", "water_purifier", "induction"], "phone": "020-0000-0103"},
    {"name": "Kulkarni Multi-brand Repairs, Kothrud (sample)", "city": "Pune", "kind": "multibrand", "brands": [], "cats": ["mixer_grinder", "electric_iron", "ceiling_fan", "geyser", "kettle", "induction", "microwave", "water_purifier"], "phone": "020-0000-0201"},
    {"name": "Deccan Cooling & Appliance Repairs (sample)", "city": "Pune", "kind": "multibrand", "brands": [], "cats": ["refrigerator", "washing_machine", "air_conditioner", "television"], "phone": "020-0000-0202"},
    {"name": "Laptop & Mobile Clinic, Aundh (sample)", "city": "Pune", "kind": "multibrand", "brands": [], "cats": ["laptop", "smartphone", "earphones", "router", "watch"], "phone": "020-0000-0203"},
]

# ---------------------------------------------------------------- how to cancel (official help pages)
CANCEL_PAGES = {
    "Netflix": "https://help.netflix.com",
    "Spotify": "https://support.spotify.com",
    "YouTube Music": "https://support.google.com/youtubemusic",
    "Google One": "https://support.google.com/googleone",
    "Jio Fiber": "https://www.jio.com/help",
    "Airtel": "https://www.airtel.in/help",
}
