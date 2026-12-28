package app.hod.core

import androidx.annotation.DrawableRes
import app.hod.R

/**
 * The icons a habit can wear, in the order the editor shows them.
 *
 * The database stores the name; the explicit table keeps the drawables visible
 * to the resource shrinker.
 */
val habitIcons: Map<String, Int> = linkedMapOf(
    "fire" to R.drawable.ic_fire,
    "star" to R.drawable.ic_star,
    "heart" to R.drawable.ic_heart,
    "lightning" to R.drawable.ic_lightning,
    "target" to R.drawable.ic_target,
    "trophy" to R.drawable.ic_trophy,
    "crown" to R.drawable.ic_crown,
    "sparkle" to R.drawable.ic_sparkle,
    "mountains" to R.drawable.ic_mountains,
    "flag" to R.drawable.ic_flag,
    "mosque" to R.drawable.ic_mosque,
    "star_and_crescent" to R.drawable.ic_star_and_crescent,
    "hands_praying" to R.drawable.ic_hands_praying,
    "book_open_text" to R.drawable.ic_book_open_text,
    "book_open" to R.drawable.ic_book_open,
    "books" to R.drawable.ic_books,
    "graduation_cap" to R.drawable.ic_graduation_cap,
    "translate" to R.drawable.ic_translate,
    "note_pencil" to R.drawable.ic_note_pencil,
    "notebook" to R.drawable.ic_notebook,
    "barbell" to R.drawable.ic_barbell,
    "person_simple_run" to R.drawable.ic_person_simple_run,
    "person_simple_walk" to R.drawable.ic_person_simple_walk,
    "bicycle" to R.drawable.ic_bicycle,
    "footprints" to R.drawable.ic_footprints,
    "drop" to R.drawable.ic_drop,
    "apple_logo" to R.drawable.ic_apple_logo,
    "carrot" to R.drawable.ic_carrot,
    "orange" to R.drawable.ic_orange,
    "leaf" to R.drawable.ic_leaf,
    "sun_horizon" to R.drawable.ic_sun_horizon,
    "sun" to R.drawable.ic_sun,
    "moon_stars" to R.drawable.ic_moon_stars,
    "bed" to R.drawable.ic_bed,
    "alarm" to R.drawable.ic_alarm,
    "brain" to R.drawable.ic_brain,
    "tooth" to R.drawable.ic_tooth,
    "shower" to R.drawable.ic_shower,
    "plant" to R.drawable.ic_plant,
    "broom" to R.drawable.ic_broom,
    "cigarette_slash" to R.drawable.ic_cigarette_slash,
    "cigarette" to R.drawable.ic_cigarette,
    "prohibit" to R.drawable.ic_prohibit,
    "device_mobile_slash" to R.drawable.ic_device_mobile_slash,
    "device_mobile" to R.drawable.ic_device_mobile,
    "game_controller" to R.drawable.ic_game_controller,
    "television_simple" to R.drawable.ic_television_simple,
    "chat_circle_slash" to R.drawable.ic_chat_circle_slash,
    "smiley_angry" to R.drawable.ic_smiley_angry,
    "eye_slash" to R.drawable.ic_eye_slash,
    "cookie" to R.drawable.ic_cookie,
    "coffee" to R.drawable.ic_coffee,
    "hamburger" to R.drawable.ic_hamburger,
    "wine" to R.drawable.ic_wine,
    "pill" to R.drawable.ic_pill,
    "wallet" to R.drawable.ic_wallet,
    "coins" to R.drawable.ic_coins,
    "users_three" to R.drawable.ic_users_three,
    "phone" to R.drawable.ic_phone,
    "hand_heart" to R.drawable.ic_hand_heart,
    "smiley" to R.drawable.ic_smiley,
    "music_notes" to R.drawable.ic_music_notes,
    "palette" to R.drawable.ic_palette,
    "briefcase" to R.drawable.ic_briefcase,
    "snowflake" to R.drawable.ic_snowflake,
    "campfire" to R.drawable.ic_campfire,
)

@DrawableRes
fun habitIcon(name: String): Int = habitIcons[name] ?: R.drawable.ic_star
