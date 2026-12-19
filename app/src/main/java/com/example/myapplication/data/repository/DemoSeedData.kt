package com.example.myapplication.data.repository

import com.example.myapplication.data.model.FoodPost
import com.example.myapplication.data.model.FoodReaction
import com.example.myapplication.data.model.FoodType
import com.example.myapplication.data.model.FriendRequest
import com.example.myapplication.data.model.FriendRequestStatus
import com.example.myapplication.data.model.RecipeInfo
import com.example.myapplication.data.model.RestaurantInfo
import com.example.myapplication.data.model.User
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

internal data class DemoSnapshot(
    val feed: List<FoodPost>,
    val discovery: List<FoodPost>,
    val memories: List<FoodPost>,
    val friends: List<User>,
    val pendingRequests: List<FriendRequest>,
)

internal object DemoSeedData {
    private const val ONE_MINUTE_MS = 60_000L

    val sampleUsers: List<User> =
        listOf(
            User(
                uid = "user_marco",
                username = "chef_marco",
                displayName = "Marco Rossi",
                photoUrl = "https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=150",
                bio = "Artisan Sourdough & Handmade Pasta nerd 🍝",
                streakCount = 12,
            ),
            User(
                uid = "user_sophie",
                username = "sophie_eats",
                displayName = "Sophie Lin",
                photoUrl = "https://images.unsplash.com/photo-1494790108377-be9c29b29330?w=150",
                bio = "Matcha addict & ramen explorer in Tokyo 🍜🍵",
                streakCount = 8,
            ),
            User(
                uid = "user_kenji",
                username = "taco_kenji",
                displayName = "Kenji Lopez",
                photoUrl = "https://images.unsplash.com/photo-1500648767791-00dcc994a43e?w=150",
                bio = "Street food hunter & homemade carnitas fanatic 🌮",
                streakCount = 15,
            ),
        )

    fun createDemoSnapshot(nowMillis: Long = System.currentTimeMillis()): DemoSnapshot {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        val today = sdf.format(cal.time)
        cal.add(Calendar.DAY_OF_YEAR, -1)
        val yesterday = sdf.format(cal.time)
        val yesterdayTs = cal.timeInMillis

        cal.add(Calendar.DAY_OF_YEAR, -1)
        val twoDaysAgo = sdf.format(cal.time)
        val twoDaysAgoTs = cal.timeInMillis

        cal.add(Calendar.DAY_OF_YEAR, -1)
        val threeDaysAgo = sdf.format(cal.time)
        val threeDaysAgoTs = cal.timeInMillis

        return DemoSnapshot(
            feed = buildFeedPosts(today, nowMillis),
            discovery = buildDiscoveryPosts(today, nowMillis),
            memories =
                buildMemoryPosts(
                    yesterday = yesterday,
                    yesterdayTs = yesterdayTs,
                    twoDaysAgo = twoDaysAgo,
                    twoDaysAgoTs = twoDaysAgoTs,
                    threeDaysAgo = threeDaysAgo,
                    threeDaysAgoTs = threeDaysAgoTs,
                ),
            friends = sampleUsers,
            pendingRequests =
                listOf(
                    FriendRequest(
                        id = "req_1",
                        fromUserId = "user_elena",
                        fromUsername = "baker_elena",
                        fromDisplayName = "Elena Rostova",
                        fromPhotoUrl = "https://images.unsplash.com/photo-1544005313-94ddf0286df2?w=150",
                        status = FriendRequestStatus.PENDING,
                    ),
                ),
        )
    }

    private fun buildFeedPosts(
        today: String,
        nowMillis: Long,
    ): List<FoodPost> =
        listOf(
            FoodPost(
                id = "post_1",
                userId = "user_marco",
                username = "chef_marco",
                userDisplayName = "Marco Rossi",
                userPhotoUrl = "https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=150",
                foodImageUrl = "https://images.unsplash.com/photo-1551183053-bf91a1d81141?w=800",
                selfieImageUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=400",
                timestamp = nowMillis - 35 * ONE_MINUTE_MS,
                dateString = today,
                isLate = false,
                caption = "Freshly rolled tagliolini with black summer truffle and aged Pecorino Romano! 🧀",
                foodType = FoodType.HOMEMADE,
                recipeInfo =
                    RecipeInfo(
                        title = "Artisan Truffle Tagliolini",
                        prepTimeMinutes = 20,
                        cookTimeMinutes = 10,
                        difficulty = "Medium",
                        ingredients =
                            listOf(
                                "Semolina flour (200g)",
                                "2 whole eggs",
                                "Fresh black truffle",
                                "Pecorino Romano (80g)",
                                "Black pepper",
                            ),
                        instructions =
                            "Emulsify crushed black pepper with pasta water and grated pecorino. " +
                                "Swirl hot pasta until silky cream forms.",
                        chefTip = "Never add cream! The starch water + pecorino makes the magic emulsion.",
                    ),
                reactions =
                    listOf(
                        FoodReaction("guest_101", "tasty_foodie", "🤤"),
                        FoodReaction("user_sophie", "sophie_eats", "🧑‍🍳"),
                        FoodReaction("user_kenji", "taco_kenji", "🔥"),
                    ),
            ),
            FoodPost(
                id = "post_2",
                userId = "user_sophie",
                username = "sophie_eats",
                userDisplayName = "Sophie Lin",
                userPhotoUrl = "https://images.unsplash.com/photo-1494790108377-be9c29b29330?w=150",
                foodImageUrl = "https://images.unsplash.com/photo-1569718212165-3a8278d5f624?w=800",
                selfieImageUrl = "https://images.unsplash.com/photo-1517841905240-472988babdf9?w=400",
                timestamp = nowMillis - 120 * ONE_MINUTE_MS,
                dateString = today,
                isLate = true,
                lateMinutes = 24,
                caption = "Waited 45 mins in the rain for this rich 18-hour broth tonkotsu. Beyond worth it!",
                foodType = FoodType.RESTAURANT,
                restaurantInfo =
                    RestaurantInfo(
                        name = "Ichiran Shibuya",
                        location = "Tokyo, Japan",
                        priceTier = "$$",
                        rating = 5,
                        mustTryDish = "Signature Spicy Tonkotsu with Ajitama egg",
                        cuisine = "Japanese Ramen",
                    ),
                reactions =
                    listOf(
                        FoodReaction("user_marco", "chef_marco", "🤌"),
                        FoodReaction("user_kenji", "taco_kenji", "😋"),
                    ),
            ),
            FoodPost(
                id = "post_3",
                userId = "user_kenji",
                username = "taco_kenji",
                userDisplayName = "Kenji Lopez",
                userPhotoUrl = "https://images.unsplash.com/photo-1500648767791-00dcc994a43e?w=150",
                foodImageUrl = "https://images.unsplash.com/photo-1565299585323-38d6b0865b47?w=800",
                selfieImageUrl = "https://images.unsplash.com/photo-1506794778202-cad84cf45f1d?w=400",
                timestamp = nowMillis - 240 * ONE_MINUTE_MS,
                dateString = today,
                isLate = false,
                caption = "Birria quesatacos with rich consommé dipping broth. Crisp exterior, tender beef!",
                foodType = FoodType.RESTAURANT,
                restaurantInfo =
                    RestaurantInfo(
                        name = "La Taqueria del Sol",
                        location = "Austin, TX",
                        priceTier = "$",
                        rating = 5,
                        mustTryDish = "Birria Tacos with Consomé",
                        cuisine = "Mexican",
                    ),
                reactions =
                    listOf(
                        FoodReaction("user_marco", "chef_marco", "🔥"),
                    ),
            ),
        )

    private fun buildDiscoveryPosts(
        today: String,
        nowMillis: Long,
    ): List<FoodPost> =
        listOf(
            FoodPost(
                id = "disc_1",
                userId = "user_tokyo",
                username = "tokyo_souffle",
                userDisplayName = "Haruto Tanaka",
                userPhotoUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=150",
                foodImageUrl = "https://images.unsplash.com/photo-1528207776546-365bb710ee93?w=800",
                selfieImageUrl = "https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=400",
                timestamp = nowMillis - 15 * ONE_MINUTE_MS,
                dateString = today,
                isLate = false,
                caption = "Ultra jiggle soufflé pancakes with pure Uji matcha dusting! 🥞🍵",
                foodType = FoodType.HOMEMADE,
                recipeInfo =
                    RecipeInfo(
                        title = "Japanese Soufflé Pancakes",
                        prepTimeMinutes = 20,
                        cookTimeMinutes = 15,
                        difficulty = "Hard",
                        ingredients = listOf("Egg whites (whipped stiff)", "Cake flour", "Milk", "Matcha powder", "Powdered sugar"),
                        instructions = "Gently fold meringue into yolk batter. Cook low and slow with a splash of steam in the pan.",
                        chefTip = "Don't open the lid too early or the soufflé will deflate!",
                    ),
                reactions =
                    listOf(
                        FoodReaction("user_sophie", "sophie_eats", "🤤"),
                        FoodReaction("user_kenji", "taco_kenji", "🔥"),
                    ),
            ),
            FoodPost(
                id = "disc_2",
                userId = "user_napoli",
                username = "napoli_pizzeria",
                userDisplayName = "Gennaro Esposito",
                userPhotoUrl = "https://images.unsplash.com/photo-1500648767791-00dcc994a43e?w=150",
                foodImageUrl = "https://images.unsplash.com/photo-1513104890138-7c749659a591?w=800",
                selfieImageUrl = "https://images.unsplash.com/photo-1506794778202-cad84cf45f1d?w=400",
                timestamp = nowMillis - 75 * ONE_MINUTE_MS,
                dateString = today,
                isLate = false,
                caption = "90 seconds at 900°F in our oak wood oven. San Marzano tomatoes & fresh fior di latte 🍕",
                foodType = FoodType.RESTAURANT,
                restaurantInfo =
                    RestaurantInfo(
                        name = "Pizzeria Da Attilio",
                        location = "Naples, Italy",
                        priceTier = "$$",
                        rating = 5,
                        mustTryDish = "Pizza Margherita con Mozzarella di Bufala",
                        cuisine = "Neapolitan Pizza",
                    ),
                reactions =
                    listOf(
                        FoodReaction("user_marco", "chef_marco", "🤌"),
                    ),
            ),
            FoodPost(
                id = "disc_3",
                userId = "user_sydney",
                username = "sydney_brunch",
                userDisplayName = "Chloe Williams",
                userPhotoUrl = "https://images.unsplash.com/photo-1494790108377-be9c29b29330?w=150",
                foodImageUrl = "https://images.unsplash.com/photo-1525351484163-7529414344d8?w=800",
                selfieImageUrl = "https://images.unsplash.com/photo-1544005313-94ddf0286df2?w=400",
                timestamp = nowMillis - 180 * ONE_MINUTE_MS,
                dateString = today,
                isLate = false,
                caption = "Morning quick fuel! Toasted sourdough, ripe hass avocado, poached egg, and dukkah crunch 🥑✨",
                foodType = FoodType.QUICK_BITE,
                reactions =
                    listOf(
                        FoodReaction("guest_101", "tasty_foodie", "❤️"),
                        FoodReaction("user_sophie", "sophie_eats", "😋"),
                    ),
            ),
            FoodPost(
                id = "disc_4",
                userId = "user_paris",
                username = "paris_boulangerie",
                userDisplayName = "Lucie Martin",
                userPhotoUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=150",
                foodImageUrl = "https://images.unsplash.com/photo-1555507036-ab1f4038808a?w=800",
                selfieImageUrl = "https://images.unsplash.com/photo-1517841905240-472988babdf9?w=400",
                timestamp = nowMillis - 300 * ONE_MINUTE_MS,
                dateString = today,
                isLate = true,
                lateMinutes = 18,
                caption = "Straight out of the oven! 72 layers of pure Normandy butter flakiness 🥐☕",
                foodType = FoodType.QUICK_BITE,
                reactions =
                    listOf(
                        FoodReaction("user_marco", "chef_marco", "🤤"),
                    ),
            ),
        )

    private fun buildMemoryPosts(
        yesterday: String,
        yesterdayTs: Long,
        twoDaysAgo: String,
        twoDaysAgoTs: Long,
        threeDaysAgo: String,
        threeDaysAgoTs: Long,
    ): List<FoodPost> =
        listOf(
            FoodPost(
                id = "mem_1",
                userId = "guest_101",
                username = "tasty_foodie",
                userDisplayName = "Alex Gourmet",
                foodImageUrl = "https://images.unsplash.com/photo-1546069901-ba9599a7e63c?w=800",
                selfieImageUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=400",
                timestamp = yesterdayTs,
                dateString = yesterday,
                isLate = false,
                caption = "Tropical dragonfruit & berry bowl with chia seeds and raw honey 🍓🍍",
                foodType = FoodType.HOMEMADE,
                recipeInfo =
                    RecipeInfo(
                        title = "Antioxidant Superfood Acai Bowl",
                        prepTimeMinutes = 10,
                        cookTimeMinutes = 0,
                        difficulty = "Easy",
                        ingredients = listOf("Frozen organic acai packet", "1 frozen banana", "Almond milk (100ml)", "Granola", "Blueberries", "Honey"),
                        instructions = "Blend frozen acai and banana until thick soft-serve consistency. Top with crunchy granola and fresh fruit.",
                        chefTip = "Keep the liquid minimal so your toppings don't sink!",
                    ),
                reactions =
                    listOf(
                        FoodReaction("user_sophie", "sophie_eats", "❤️"),
                        FoodReaction("user_marco", "chef_marco", "😋"),
                    ),
            ),
            FoodPost(
                id = "mem_2",
                userId = "guest_101",
                username = "tasty_foodie",
                userDisplayName = "Alex Gourmet",
                foodImageUrl = "https://images.unsplash.com/photo-1568901346375-23c9450c58cd?w=800",
                selfieImageUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=400",
                timestamp = twoDaysAgoTs,
                dateString = twoDaysAgo,
                isLate = true,
                lateMinutes = 15,
                caption = "Smash burger with caramelized onions and house smoked gouda cheese melt 🍔",
                foodType = FoodType.RESTAURANT,
                restaurantInfo =
                    RestaurantInfo(
                        name = "The Heritage Burger Bar",
                        location = "Downtown San Francisco",
                        priceTier = "$$",
                        rating = 5,
                        mustTryDish = "Double Truffle Smash Burger",
                        cuisine = "American Gourmet",
                    ),
                reactions =
                    listOf(
                        FoodReaction("user_kenji", "taco_kenji", "🤤"),
                        FoodReaction("user_marco", "chef_marco", "🔥"),
                    ),
            ),
            FoodPost(
                id = "mem_3",
                userId = "guest_101",
                username = "tasty_foodie",
                userDisplayName = "Alex Gourmet",
                foodImageUrl = "https://images.unsplash.com/photo-1579871494447-9811cf80d66c?w=800",
                selfieImageUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=400",
                timestamp = threeDaysAgoTs,
                dateString = threeDaysAgo,
                isLate = false,
                caption = "Chef's Omakase: Otoro, Uni, and fresh Tasmanian salmon nigiri 🍣",
                foodType = FoodType.RESTAURANT,
                restaurantInfo =
                    RestaurantInfo(
                        name = "Sushi Omakase Jin",
                        location = "San Francisco, CA",
                        priceTier = "$$$$",
                        rating = 5,
                        mustTryDish = "Aburi Otoro with Caviar",
                        cuisine = "Japanese Sushi",
                    ),
                reactions =
                    listOf(
                        FoodReaction("user_sophie", "sophie_eats", "🤌"),
                    ),
            ),
        )
}
