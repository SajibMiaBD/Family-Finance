package com.example.core

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Agriculture
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.BusinessCenter
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.CleanHands
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Egg
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.LaptopMac
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.RequestQuote
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SetMeal
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import org.json.JSONArray
import org.json.JSONObject

data class CustomCategorySpec(
    val id: String,
    val name: String,
    val isIncome: Boolean
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("isIncome", isIncome)
    }

    companion object {
        fun parseList(json: String): List<CustomCategorySpec> {
            if (json.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(json)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val id = o.optString("id").trim()
                        val name = o.optString("name").trim()
                        if (id.isNotEmpty() && name.isNotEmpty()) {
                            add(CustomCategorySpec(id = id, name = name, isIncome = o.optBoolean("isIncome", false)))
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }

        fun serializeList(list: List<CustomCategorySpec>): String {
            val arr = JSONArray()
            list.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }
    }
}

data class CategoryDef(
    val id: String,
    val nameBn: String,
    val nameEn: String,
    val icon: ImageVector,
    val color: Color,
    val isIncome: Boolean
) {
    fun label(isBn: Boolean): String = if (isBn) nameBn else nameEn
}

object FinanceCategories {
    val incomeCategories = listOf(
        CategoryDef("salary", "বেতন", "Salary", Icons.Outlined.Work, Color(0xFF0D7A52), true),
        CategoryDef("business", "ব্যবসা", "Business", Icons.Outlined.BusinessCenter, Color(0xFF0E7490), true),
        CategoryDef("tuition", "টিউশন", "Tuition", Icons.Outlined.School, Color(0xFF1B5E9E), true),
        CategoryDef("house_rent_in", "বাড়ি ভাড়া আয়", "House Rent", Icons.Outlined.Home, Color(0xFF0F766E), true),
        CategoryDef("freelancing", "ফ্রিল্যান্সিং", "Freelancing", Icons.Outlined.LaptopMac, Color(0xFF6D28D9), true),
        CategoryDef("agriculture", "কৃষি আয়", "Agricultural Income", Icons.Outlined.Agriculture, Color(0xFF15803D), true),
        CategoryDef("gift", "উপহার", "Gift", Icons.Outlined.CardGiftcard, Color(0xFFD97706), true),
        CategoryDef("other_income", "অন্যান্য আয়", "Other Income", Icons.Outlined.Payments, Color(0xFF475569), true)
    )

    val expenseCategories = listOf(
        CategoryDef("grocery", "বাজার", "Grocery", Icons.Outlined.ShoppingCart, Color(0xFF0D7A52), false),
        CategoryDef("vegetables", "শাকসবজি", "Vegetables", Icons.Outlined.Eco, Color(0xFF16A34A), false),
        CategoryDef("fish_meat", "মাছ ও মাংস", "Fish and Meat", Icons.Outlined.SetMeal, Color(0xFFC93B3B), false),
        CategoryDef("fruits", "ফলমূল", "Fruits", Icons.Outlined.Spa, Color(0xFFEA580C), false),
        CategoryDef("dairy_eggs", "দুধ ও ডিম", "Dairy & Eggs", Icons.Outlined.Egg, Color(0xFFD97706), false),
        CategoryDef("spices_oil", "তেল ও মসলা", "Oil & Spices", Icons.Outlined.Restaurant, Color(0xFFB45309), false),
        CategoryDef("snacks_drinks", "নাস্তা ও পানীয়", "Snacks & Drinks", Icons.Outlined.LocalCafe, Color(0xFF7C3AED), false),
        CategoryDef("food", "খাবার", "Food", Icons.Outlined.Restaurant, Color(0xFFD97706), false),
        CategoryDef("toiletries", "প্রসাধনী ও পরিচ্ছন্নতা", "Toiletries & Cleaning", Icons.Outlined.CleanHands, Color(0xFF0284C7), false),
        CategoryDef("baby_care", "শিশু সামগ্রী", "Baby Care", Icons.Outlined.ChildCare, Color(0xFFDB2777), false),
        CategoryDef("education", "শিক্ষা", "Education", Icons.Outlined.School, Color(0xFF1B5E9E), false),
        CategoryDef("medical", "চিকিৎসা", "Medical", Icons.Outlined.LocalHospital, Color(0xFFDC2626), false),
        CategoryDef("electricity", "বিদ্যুৎ বিল", "Electricity Bill", Icons.Outlined.Bolt, Color(0xFFCA8A04), false),
        CategoryDef("gas", "গ্যাস বিল", "Gas Bill", Icons.Outlined.LocalGasStation, Color(0xFFEA580C), false),
        CategoryDef("water", "পানি বিল", "Water Bill", Icons.Outlined.WaterDrop, Color(0xFF0284C7), false),
        CategoryDef("internet", "ইন্টারনেট বিল", "Internet Bill", Icons.Outlined.Wifi, Color(0xFF4F46E5), false),
        CategoryDef("transport", "যাতায়াত", "Transportation", Icons.Outlined.DirectionsBus, Color(0xFF0E7490), false),
        CategoryDef("clothing", "পোশাক", "Clothing", Icons.Outlined.Checkroom, Color(0xFFBE185D), false),
        CategoryDef("house_rent", "বাড়ি ভাড়া", "House Rent", Icons.Outlined.Home, Color(0xFF7C3AED), false),
        CategoryDef("entertainment", "বিনোদন", "Entertainment", Icons.Outlined.Movie, Color(0xFF9333EA), false),
        CategoryDef("household", "ঘরোয়া সামগ্রী", "Household Items", Icons.Outlined.ShoppingBag, Color(0xFF0F766E), false),
        CategoryDef("personal", "ব্যক্তিগত খরচ", "Personal Expenses", Icons.Outlined.Person, Color(0xFF64748B), false),
        CategoryDef("loan_payment", "ঋণ পরিশোধ", "Loan Payment", Icons.Outlined.RequestQuote, Color(0xFFB45309), false),
        CategoryDef("other_expense", "অন্যান্য খরচ", "Other Expenses", Icons.Outlined.MoreHoriz, Color(0xFF475569), false)
    )

    val specialTransfer = CategoryDef("transfer", "স্থানান্তর", "Transfer", Icons.Outlined.AccountBalance, Color(0xFF1B5E9E), false)
    val specialSavings = CategoryDef("savings", "সঞ্চয়", "Savings", Icons.Outlined.Payments, Color(0xFF0D7A52), false)
    val specialDebt = CategoryDef("debt", "ঋণ / ধার", "Debt / Loan", Icons.Outlined.RequestQuote, Color(0xFFD97706), false)

    val allCategories = incomeCategories + expenseCategories + listOf(specialTransfer, specialSavings, specialDebt)

    @Volatile
    private var customCategories: List<CategoryDef> = emptyList()

    @Volatile
    private var hiddenCategoryIds: Set<String> = emptySet()

    fun updateCustomCategories(json: String) {
        val specs = CustomCategorySpec.parseList(json)
        customCategories = specs.map { spec ->
            CategoryDef(
                id = spec.id,
                nameBn = spec.name,
                nameEn = spec.name,
                icon = Icons.Outlined.Label,
                color = if (spec.isIncome) Color(0xFF0F766E) else Color(0xFF0284C7),
                isIncome = spec.isIncome
            )
        }
    }

    fun updateHiddenCategoryIds(json: String) {
        if (json.isBlank()) {
            hiddenCategoryIds = emptySet()
            return
        }
        hiddenCategoryIds = runCatching {
            val arr = JSONArray(json)
            buildSet {
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i).trim()
                    if (id.isNotEmpty()) add(id)
                }
            }
        }.getOrDefault(emptySet())
    }

    fun parseHiddenCategoryIds(json: String): Set<String> {
        if (json.isBlank()) return emptySet()
        return runCatching {
            val arr = JSONArray(json)
            buildSet {
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i).trim()
                    if (id.isNotEmpty()) add(id)
                }
            }
        }.getOrDefault(emptySet())
    }

    fun serializeHiddenCategoryIds(ids: Set<String>): String {
        val arr = JSONArray()
        ids.sorted().forEach { arr.put(it) }
        return arr.toString()
    }

    fun incomeCategoriesWithCustom(): List<CategoryDef> =
        (incomeCategories + customCategories.filter { it.isIncome })
            .filter { !hiddenCategoryIds.contains(it.id) }

    fun expenseCategoriesWithCustom(): List<CategoryDef> =
        (expenseCategories + customCategories.filter { !it.isIncome })
            .filter { !hiddenCategoryIds.contains(it.id) }

    fun findById(id: String): CategoryDef =
        allCategories.firstOrNull { it.id == id }
            ?: customCategories.firstOrNull { it.id == id }
            ?: expenseCategories.last()

    private val smartCategoryRules: List<Pair<String, List<String>>> = listOf(
        // Specific compound/priority matches first
        "baby_care" to listOf(
            "ডায়াপার", "ডায়াপার", "প্যাম্পার্স", "বেবি", "শিশু", "বাচ্চা", "সেরেলাক", "ফিডার", "চুষনি", "ন্যান", "ল্যাকটোজেন", "ওয়াইপস",
            "diaper", "pampers", "baby", "cerelac", "infant", "feeder", "wipes", "lactogen", "nan"
        ),
        "medical" to listOf(
            "ওষুধ", "ঔষধ", "মেডিসিন", "নাপা", "প্যারাসিটামল", "ট্যাবলেট", "ক্যাপসুল", "সিরাপ", "ডাক্তার", "ডাঃ", "ক্লিনিক", "হাসপাতাল",
            "হসপিটাল", "ইনজেকশন", "স্যালাইন", "ওরস্যালাইন", "ব্যান্ডেজ", "তুলা", "থার্মোমিটার", "ভিটামিন", "গ্যাস্ট্রিক", "এন্টিবায়োটিক",
            "অ্যান্টিবায়োটিক", "চশমা", "ব্লাড", "টেস্ট", "ফার্মেসি", "অ্যান্টাসিড", "মলম", "আই ড্রপ", "ড্রপ",
            "medicine", "med", "napa", "paracetamol", "tablet", "capsule", "syrup", "doctor", "clinic", "hospital", "saline",
            "orsaline", "bandage", "vitamin", "pharmacy", "injection", "thermometer", "antibiotic", "seclo", "sergel", "antacid"
        ),
        "toiletries" to listOf(
            "সাবান", "শ্যাম্পু", "টুথপেস্ট", "টুথব্রাশ", "ব্রাশ", "ডিটারজেন্ট", "ওয়াশিং", "সার্ফ", "হুইল", "ভিম", "হারপিক", "লাইজল",
            "টিস্যু", "টয়লেট", "ফেসওয়াশ", "ক্রিম", "লোশন", "পাউডার", "পারফিউম", "বডি স্প্রে", "ডিওডোরেন্ট", "রেজর", "শেভিং",
            "চুলের তেল", "নারিকেল তেল", "মশার কয়েল", "কয়েল", "অ্যারোসল", "ফিনাইল", "ব্লিচিং", "স্যানিটাইজার", "ডেটল", "স্যাভলন",
            "মাউথওয়াশ", "হ্যান্ডওয়াশ", "প্যাড", "ন্যাপকিন", "স্ক্রাবার", "ঝাড়ু", "মপ", "ডিশওয়াশ",
            "soap", "shampoo", "toothpaste", "toothbrush", "detergent", "surf", "wheel", "vim", "harpic", "lizol", "tissue",
            "facewash", "cream", "lotion", "powder", "perfume", "spray", "razor", "shaving", "hair oil", "coconut oil", "coil",
            "aerosol", "sanitizer", "dettol", "savlon", "handwash", "dishwash", "bleach", "napkin", "pad", "cleaner"
        ),
        "education" to listOf(
            "বই", "খাতা", "কলম", "পেন্সিল", "রাবার", "শার্পনার", "স্কেল", "জ্যামিতি", "স্কুল ব্যাগ", "স্কুল", "কলেজ", "টিউশন",
            "কোচিং", "পরীক্ষা", "ফি", "ফটোকপি", "প্রিন্ট", "মার্কার", "স্ট্যাপলার", "আঠা", "নোটবুক", "ডায়েরি", "ক্যালকুলেটর",
            "book", "notebook", "khata", "pen", "pencil", "eraser", "scale", "school", "college", "tuition", "coaching",
            "exam", "fee", "photocopy", "print", "marker", "stationery", "diary", "calculator"
        ),
        "clothing" to listOf(
            "শার্ট", "প্যান্ট", "টি-শার্ট", "টিশার্ট", "পাঞ্জাবি", "পাজামা", "শাড়ি", "সালোয়ার", "কামিজ", "থ্রি পিস", "ওড়না",
            "জামা", "কাপড়", "জুতা", "স্যান্ডেল", "মোজা", "টুপি", "বেল্ট", "জ্যাকেট", "সোয়েটার", "লুঙ্গি", "গামছা", "তোয়ালে",
            "বোরকা", "হিজাব", "কুর্তি", "ফ্রক", "লেগিংস", "শর্টস", "দর্জি", "সেলাই",
            "shirt", "pant", "jeans", "t-shirt", "tshirt", "panjabi", "saree", "salwar", "kameez", "dress", "cloth", "shoe",
            "sandal", "socks", "cap", "belt", "jacket", "sweater", "lungi", "towel", "hijab", "tailor"
        ),
        "fish_meat" to listOf(
            "মাছ", "মাংস", "মুরগি", "মোরগ", "ব্রয়লার", "সোনালী", "গরু", "খাসি", "ছাগল", "হাঁস", "কবুতর", "ইলিশ", "রুই",
            "কাতলা", "মৃগেল", "পাঙ্গাস", "তেলাপিয়া", "কৈ", "কই", "শিং", "মাগুর", "চিংড়ি", "শুঁটকি", "শুটকি", "পুঁটি",
            "বোয়াল", "আইড়", "পাবদা", "টেংরা", "ট্যাংরা", "কোরাল", "রূপচাঁদা", "লইট্টা", "কাচকি", "মলা", "কলিজা", "ভুঁড়ি",
            "fish", "meat", "chicken", "beef", "mutton", "duck", "hilsha", "ilish", "rui", "katla", "prawn", "shrimp",
            "pangas", "tilapia", "dried fish", "shutki", "liver"
        ),
        "dairy_eggs" to listOf(
            "দুধ", "ডিম", "দই", "ঘি", "মাখন", "বাটার", "পনির", "চিজ", "ছানা", "গুঁড়ো দুধ", "পাউডার দুধ", "কনডেন্সড মিল্ক",
            "লাবাং", "মালাই", "ডানো", "মার্কস", "আড়ং দুধ", "মিল্কভিটা", "ফার্মের ডিম", "হাঁসের ডিম", "দেশি ডিম",
            "মুরগির ডিম", "গরুর দুধ", "খাঁটি দুধ", "লিকুইড দুধ", "কোয়েলের ডিম",
            "milk", "egg", "eggs", "yogurt", "curd", "doi", "ghee", "butter", "cheese", "paneer", "condensed milk", "milk powder"
        ),
        // Compound overrides that would otherwise collide with fruits/vegetables/spices
        "vegetables" to listOf("কাঁচা কলা", "পেঁয়াজকলি", "পেয়াজকলি", "ধনেপাতা"),
        "spices_oil" to listOf("মরিচ গুঁড়া", "গুঁড়া মরিচ", "শুকনা মরিচ", "মরিচের গুঁড়া", "লাল মরিচ", "সরিষার তেল", "সয়াবিন তেল"),
        "fruits" to listOf(
            "ফল", "আম", "কলা", "আপেল", "কমলা", "মাল্টা", "আঙুর", "আঙ্গুর", "তরমুজ", "লিচু", "কাঁঠাল", "পেঁপে", "পেপে",
            "আনারস", "পেয়ারা", "পেয়ারা", "খেজুর", "ডালিম", "বেদানা", "নাশপাতি", "জাম", "জামরুল", "কামরাঙ্গা", "সফেদা",
            "কুল", "বরই", "তাল", "বাঙ্গি", "ডাব", "নারকেল", "নারিকেল", "স্ট্রবেরি", "কিউই", "আনার", "আমড়া", "জলপাই",
            "fruit", "mango", "banana", "apple", "orange", "malta", "grape", "watermelon", "litchi", "jackfruit", "papaya",
            "pineapple", "guava", "date", "dates", "pomegranate", "pear", "strawberry", "coconut", "olive"
        ),
        "vegetables" to listOf(
            "শাক", "সবজি", "আলু", "বেগুন", "টমেটো", "টমাটো", "পটল", "লাউ", "কুমড়া", "মিষ্টি কুমড়া", "চালকুমড়া", "ঝিঙে", "ঝিঙ্গা",
            "চিচিঙ্গা", "ঢেঁড়স", "ঢেঁড়স", "ভেন্ডি", "করলা", "উচ্ছে", "কাকরোল", "শসা", "গাজর", "মুলা", "ফুলকপি", "বাঁধাকপি",
            "ওলকপি", "শিম", "বরবটি", "মটরশুঁটি", "কাঁচামরিচ", "কাঁচা মরিচ", "মরিচ", "কচু", "কচুর লতি", "মুখী", "সজনে",
            "ডাঁটা", "পালং", "লালশাক", "পুঁইশাক", "কলমি", "লাউশাক", "পাটশাক", "পুদিনা", "লেবু", "বিনস",
            "vegetable", "veg", "potato", "alu", "eggplant", "brinjal", "tomato", "gourd", "pumpkin", "okra", "cucumber",
            "carrot", "radish", "cauliflower", "cabbage", "spinach", "bean", "beans", "chili", "lemon", "capsicum", "broccoli", "coriander"
        ),
        "spices_oil" to listOf(
            "তেল", "সয়াবিন", "সয়াবিন", "সরিষা", "অলিভ অয়েল", "পেঁয়াজ", "পেয়াজ", "পিঁয়াজ", "পিয়াজ", "রসুন", "রসূন",
            "আদা", "হলুদ", "জিরা", "ধনিয়া", "পাঁচফোড়ন", "দারুচিনি", "এলাচ", "লবঙ্গ",
            "তেজপাতা", "জয়ফল", "জয়ত্রী", "মসলা", "মশলা", "লবণ", "চিনি", "গুড়", "ভিনেগার", "সস", "সয়া সস", "কাসুন্দি",
            "সরিষা বাটা", "গরম মসলা", "বিরিয়ানি মসলা", "মেথি", "কালোজিরা", "মৌরি", "টেস্টিং সল্ট",
            "oil", "soybean", "mustard oil", "olive oil", "onion", "garlic", "ginger", "turmeric", "cumin", "coriander powder",
            "spice", "masala", "salt", "sugar", "jaggery", "vinegar", "sauce", "cardamom", "cinnamon", "clove", "bay leaf"
        ),
        "snacks_drinks" to listOf(
            "চা", "চাপাতা", "চা পাতা", "কফি", "বিস্কুট", "কেক", "চিপস", "চকলেট", "চকোলেট", "আইসক্রিম", "জুস", "কোক", "পেপসি",
            "স্প্রাইট", "ফান্টা", "মিরিন্ডা", "সফট ড্রিংক", "কোমল পানীয়", "মিনারেল ওয়াটার", "পানির বোতল", "এনার্জি ড্রিংক",
            "মুড়ি", "চানাচুর", "বাদাম", "চিঁড়া", "খই", "পাউরুটি", "ব্রেড", "বান", "টোস্ট", "নুডুলস", "ম্যাগি", "পাস্তা",
            "স্যান্ডউইচ", "বার্গার", "পিৎজা", "পিজ্জা", "সিঙ্গারা", "সমুচা", "ফুচকা", "চটপটি", "মিষ্টি", "রসগোল্লা", "জিলাপি",
            "পিঠা", "লাচ্ছি", "শরবত", "জেলি", "জ্যাম", "হর্লিক্স", "কমপ্ল্যান", "বোর্নভিটা", "মধু", "পপকর্ন",
            "tea", "coffee", "biscuit", "cookie", "cake", "chips", "chocolate", "ice cream", "juice", "coke", "pepsi", "sprite",
            "soda", "drink", "water bottle", "mineral water", "muri", "chanachur", "nuts", "bread", "bun", "toast", "noodles",
            "maggi", "pasta", "pizza", "burger", "sweets", "jam", "jelly", "horlicks", "honey", "snack", "popcorn"
        ),
        "food" to listOf(
            "বিরিয়ানি", "কাচ্চি", "তেহারি", "খিচুড়ি", "পোলাও", "ভাত", "রেস্টুরেন্ট", "হোটেল", "লাঞ্চ", "ডিনার", "নাস্তা",
            "ব্রেকফাস্ট", "কাবাব", "গ্রিল", "ফ্রাইড রাইস", "চাউমিন", "হালিম", "রোল", "পরোটা", "নান", "ডালপুরি",
            "biryani", "kacchi", "tehari", "khichuri", "polao", "restaurant", "lunch", "dinner", "breakfast", "kebab", "grill", "paratha", "naan", "food"
        ),
        "transport" to listOf(
            "ভাড়া", "বাস", "রিকশা", "অটো", "সিএনজি", "উবার", "পাঠাও", "ট্যাক্সি", "ট্রেন", "লঞ্চ", "বিমান", "পেট্রোল", "অকটেন",
            "ডিজেল", "জ্বালানি", "মবিল", "বাইক", "গাড়ি", "পার্কিং", "টোল", "টিকেট",
            "bus", "rickshaw", "cng", "uber", "pathao", "taxi", "train", "launch", "flight", "petrol", "octane", "diesel", "fuel", "bike", "parking", "toll", "ticket"
        ),
        "electricity" to listOf("বিদ্যুৎ", "কারেন্ট", "ডেসকো", "ডিপিডিসি", "নেসকো", "পল্লী বিদ্যুৎ", "electricity", "desco", "dpdc", "nesco", "electric bill"),
        "gas" to listOf("গ্যাস", "সিলিন্ডার", "এলপিজি", "তিতাস", "বাখরাবাদ", "gas", "cylinder", "lpg", "titas"),
        "water" to listOf("পানি বিল", "ওয়াসা", "wasa", "water bill"),
        "internet" to listOf("ইন্টারনেট", "ওয়াইফাই", "ব্রডব্যান্ড", "এমবি", "রিচার্জ", "মোবাইল বিল", "ফ্লেক্সিলোড", "internet", "wifi", "broadband", "recharge", "mobile bill"),
        "house_rent" to listOf("বাড়ি ভাড়া", "বাসা ভাড়া", "মেস ভাড়া", "ফ্ল্যাট ভাড়া", "দারোয়ান", "সার্ভিস চার্জ", "house rent", "flat rent", "service charge"),
        "household" to listOf(
            "বালতি", "মগ", "থালা", "বাটি", "গ্লাস", "চামচ", "কড়াই", "পাতিল", "ফ্রাইপ্যান", "বটি", "ছুরি", "বোতল", "জার", "কন্টেইনার",
            "বাল্ব", "লাইট", "ফ্যান", "সুইচ", "সকেট", "মাল্টিপ্লাগ", "ব্যাটারি", "তালা", "চাবি", "পর্দা", "চাদর", "বালিশ", "মশারি",
            "কম্বল", "তোশক", "পাপোশ", "হ্যাঙ্গার", "ছাতা", "মোমবাতি", "দিয়াশলাই", "পলিথিন", "ফয়েল", "চপিং বোর্ড", "ব্লেন্ডার", "কুকার",
            "bucket", "mug", "plate", "bowl", "glass", "spoon", "pan", "knife", "bottle", "jar", "bulb", "light", "fan", "switch",
            "battery", "lock", "key", "curtain", "bedsheet", "pillow", "umbrella", "candle", "matchbox", "blender", "cooker", "mop", "broom"
        ),
        "entertainment" to listOf(
            "সিনেমা", "মুভি", "গেম", "ট্যুর", "ভ্রমণ", "পিকনিক", "পার্টি", "উপহার", "গিফট", "ফুল", "নেটফ্লিক্স", "সাবস্ক্রিপশন",
            "movie", "cinema", "game", "tour", "travel", "picnic", "party", "gift", "flower", "netflix", "subscription"
        ),
        "personal" to listOf("সেলুন", "চুল কাটা", "পার্লার", "জিম", "সিগারেট", "পান", "সুপারি", "salon", "haircut", "parlour", "gym"),
        "grocery" to listOf(
            "চাল", "চাউল", "মিনিকেট", "নাজিরশাইল", "চিনিগুঁড়া", "পোলাও চাল", "পোলাওয়ের চাল", "পোলাওয়ের চাল", "ভাতের চাল",
            "ডাল", "মসুর", "মুগ", "খেসারি", "বুট", "ছোলা",
            "আটা", "ময়দা", "সুজি", "বেসন", "সেমাই", "সাগু", "কিসমিস", "কাজু", "পেস্তা", "কাঠবাদাম", "আখরোট", "সয়াবিন বড়ি",
            "rice", "lentil", "dal", "flour", "atta", "maida", "suji", "semolina", "chickpea", "grocery", "bazar"
        )
    )

    private val multiItemSplitRegex = Regex("""[,،;|+&/।\n]+|\s+(?:এবং|ও|আর|and)\s+""", RegexOption.IGNORE_CASE)

    /**
     * Finds a matching VISIBLE expense category (custom or built-in) for a product name.
     * When multiple products (or distinct categories) are listed on a single line
     * (e.g., "আলু, ডিম, মাছ, মাংস" or "আলু ডিম মাছ মাংস"), returns "grocery" (বাজার)
     * if visible. Returns null when no existing visible category matches a single item,
     * allowing the caller to automatically create a new category named after the product.
     */
    fun findMatchingExpenseCategoryId(productName: String): String? {
        val normalized = productName.trim().lowercase()
        if (normalized.length < 2) return null

        val isDelimiter: (Char) -> Boolean = { ch ->
            ch.isWhitespace() || ch in ",،.;:/()-_|+&।!?"
        }

        fun findKeywordRange(text: String, kw: String, startFrom: Int = 0): IntRange? {
            val k = kw.trim().lowercase()
            if (k.length < 2) return null
            val wholeWordOnly = !k.contains(' ') && k.length <= 3
            var startIdx = startFrom
            while (startIdx <= text.length - k.length) {
                val found = text.indexOf(k, startIdx)
                if (found < 0) return null
                val endExclusive = found + k.length
                val validBoundary = !wholeWordOnly || (
                    (found == 0 || isDelimiter(text[found - 1])) &&
                        (endExclusive == text.length || isDelimiter(text[endExclusive]))
                    )
                if (validBoundary) return found until endExclusive
                startIdx = found + 1
            }
            return null
        }

        fun matchSingleSegment(segment: String): String? {
            if (segment.length < 2) return null
            // 1. Check visible user-created custom expense categories first
            val customMatch = customCategories.firstOrNull { cat ->
                !cat.isIncome && !hiddenCategoryIds.contains(cat.id) &&
                    cat.nameBn.trim().lowercase().let { cName ->
                        cName.length >= 2 && (findKeywordRange(segment, cName) != null || (segment.length >= 3 && cName.contains(segment)))
                    }
            }
            if (customMatch != null) return customMatch.id

            // 2. Match against visible built-in categories via specific-to-general bilingual rules
            for ((catId, keywords) in smartCategoryRules) {
                if (hiddenCategoryIds.contains(catId)) continue
                if (keywords.any { kw -> findKeywordRange(segment, kw) != null }) {
                    return catId
                }
            }

            // 3. Also match direct visible built-in Bengali/English category names
            val directBuiltIn = expenseCategories.firstOrNull { cat ->
                !hiddenCategoryIds.contains(cat.id) &&
                    (findKeywordRange(segment, cat.nameBn) != null || findKeywordRange(segment, cat.nameEn) != null)
            }
            return directBuiltIn?.id
        }

        // Step A: Explicit multi-item separators (e.g., "আলু, ডিম, মাছ, মাংস" or "ব্রেড ও বাটার")
        val segments = normalized.split(multiItemSplitRegex)
            .map { it.trim() }
            .filter { it.length >= 2 }
        if (segments.size >= 2) {
            val matchedPerSegment = segments.map { matchSingleSegment(it) }
            val distinctMatched = matchedPerSegment.filterNotNull().distinct()
            val allResolvedToSame = distinctMatched.size == 1 && matchedPerSegment.all { it != null }
            return when {
                allResolvedToSame -> distinctMatched.first()
                !hiddenCategoryIds.contains("grocery") -> "grocery"
                else -> distinctMatched.firstOrNull()
            }
        }

        // Step B: Space-separated multi-item entry (e.g., "আলু ডিম মাছ মাংস" or "চাল ডাল তেল")
        // Uses longest non-overlapping span matching so compound names like "হাঁসের ডিম" or
        // "পোলাও চাল" stay as a single category instead of falsely triggering "grocery".
        data class MatchSpan(val range: IntRange, val catId: String, val priority: Int)

        val candidates = mutableListOf<MatchSpan>()
        var priority = 0
        customCategories.forEach { cat ->
            if (!cat.isIncome && !hiddenCategoryIds.contains(cat.id)) {
                val cName = cat.nameBn.trim().lowercase()
                if (cName.length >= 2) {
                    var searchFrom = 0
                    while (searchFrom <= normalized.length - cName.length) {
                        val absRange = findKeywordRange(normalized, cName, searchFrom) ?: break
                        candidates.add(MatchSpan(absRange, cat.id, priority))
                        searchFrom = absRange.last + 1
                    }
                }
                priority++
            }
        }
        smartCategoryRules.forEach { (catId, keywords) ->
            if (!hiddenCategoryIds.contains(catId)) {
                keywords.forEach { kw ->
                    val k = kw.trim().lowercase()
                    if (k.length >= 2) {
                        var searchFrom = 0
                        while (searchFrom <= normalized.length - k.length) {
                            val absRange = findKeywordRange(normalized, k, searchFrom) ?: break
                            candidates.add(MatchSpan(absRange, catId, priority))
                            searchFrom = absRange.last + 1
                        }
                    }
                }
            }
            priority++
        }

        if (candidates.isNotEmpty()) {
            val selectedSpans = mutableListOf<MatchSpan>()
            val sorted = candidates.sortedWith(
                compareByDescending<MatchSpan> { it.range.last - it.range.first + 1 }
                    .thenBy { it.priority }
            )
            for (span in sorted) {
                val overlaps = selectedSpans.any { existing ->
                    span.range.first <= existing.range.last && span.range.last >= existing.range.first
                }
                if (!overlaps) {
                    selectedSpans.add(span)
                }
            }
            val distinctCatIds = selectedSpans.map { it.catId }.distinct()
            if (distinctCatIds.size >= 2) {
                return if (!hiddenCategoryIds.contains("grocery")) "grocery" else distinctCatIds.first()
            }
            if (distinctCatIds.size == 1) {
                return distinctCatIds.first()
            }
        }

        // Step C: Fallback single-segment check (handles direct built-in names and partial custom matches)
        return matchSingleSegment(normalized)
    }

    fun suggestExpenseCategoryId(productName: String): String? {
        val normalized = productName.trim()
        if (normalized.length < 2) return null
        return findMatchingExpenseCategoryId(normalized)
            ?: if (!hiddenCategoryIds.contains("grocery")) "grocery" else null
    }

    val groceryUnits: List<Pair<String, String>> = listOf(
        "KG" to "কেজি",
        "Gram" to "গ্রাম",
        "Liter" to "লিটার",
        "Milliliter" to "মিলি",
        "Piece" to "পিস",
        "Dozen" to "ডজন",
        "Packet" to "প্যাকেট",
        "Bag" to "ব্যাগ",
        "Bottle" to "বোতল",
        "Other" to "অন্যান্য"
    )

    fun unitLabel(unit: String, isBn: Boolean): String {
        val pair = groceryUnits.firstOrNull { it.first.equals(unit, ignoreCase = true) }
        return if (pair == null) unit else if (isBn) pair.second else pair.first
    }

    val billCategories: List<Triple<String, String, String>> = listOf(
        Triple("electricity", "বিদ্যুৎ বিল", "Electricity"),
        Triple("gas", "গ্যাস বিল", "Gas"),
        Triple("water", "পানি বিল", "Water"),
        Triple("internet", "ইন্টারনেট বিল", "Internet"),
        Triple("house_rent", "বাড়ি ভাড়া", "House Rent"),
        Triple("education", "স্কুল ফি", "School Fees"),
        Triple("other_expense", "অন্যান্য বিল", "Other Bills")
    )

    val accountTypes: List<Triple<String, String, String>> = listOf(
        Triple("CASH", "নগদ টাকা", "Cash"),
        Triple("BKASH", "বিকাশ", "bKash"),
        Triple("NAGAD", "নগদ", "Nagad"),
        Triple("ROCKET", "রকেট", "Rocket"),
        Triple("BANK", "ব্যাংক হিসাব", "Bank Account"),
        Triple("OTHER", "অন্যান্য", "Other")
    )

    fun accountTypeLabel(type: String, isBn: Boolean): String {
        val found = accountTypes.firstOrNull { it.first == type }
        return if (found == null) type else if (isBn) found.second else found.third
    }
}
