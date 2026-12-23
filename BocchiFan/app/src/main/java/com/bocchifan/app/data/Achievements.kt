package com.bocchifan.app.data

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.bocchifan.app.R
import com.bocchifan.app.game.Difficulty
import com.bocchifan.app.game.GameResult
import com.bocchifan.app.game.Rank
import java.time.LocalTime

/** Logros del cuaderno de stickers. */
enum class Achievement(val emoji: String, val color: Color, @StringRes val title: Int, @StringRes val description: Int) {
    FirstLive("🎤", Color(0xFFF4A7C3), R.string.ach_first_live, R.string.ach_first_live_desc),
    FullCombo("🔗", Color(0xFF9BE1C0), R.string.ach_full_combo, R.string.ach_full_combo_desc),
    AllPerfect("💎", Color(0xFFC9B2F5), R.string.ach_all_perfect, R.string.ach_all_perfect_desc),
    RankSS("👑", Color(0xFFFFD34E), R.string.ach_rank_ss, R.string.ach_rank_ss_desc),
    Expert("🔥", Color(0xFFF7A28B), R.string.ach_expert, R.string.ach_expert_desc),
    Combo100("⚡", Color(0xFFFFE48A), R.string.ach_combo100, R.string.ach_combo100_desc),
    Combo300("🌟", Color(0xFFFFC46B), R.string.ach_combo300, R.string.ach_combo300_desc),
    Fever("🎆", Color(0xFFF59AC0), R.string.ach_fever, R.string.ach_fever_desc),
    Plays10("🎸", Color(0xFFA9C4F5), R.string.ach_plays10, R.string.ach_plays10_desc),
    Plays100("🎪", Color(0xFFB8E0F7), R.string.ach_plays100, R.string.ach_plays100_desc),
    Fails10("😵", Color(0xFFF7BFD3), R.string.ach_fails10, R.string.ach_fails10_desc),
    AllSongs("💿", Color(0xFFD5D9E6), R.string.ach_all_songs, R.string.ach_all_songs_desc),
    Mirror("🔄", Color(0xFFBDE7EE), R.string.ach_mirror, R.string.ach_mirror_desc),
    SuddenDeath("💀", Color(0xFFCFC6DA), R.string.ach_sudden, R.string.ach_sudden_desc),
    Daily("📅", Color(0xFFC6E8A5), R.string.ach_daily, R.string.ach_daily_desc),
    Streak7("🏆", Color(0xFFFFD98A), R.string.ach_streak7, R.string.ach_streak7_desc),
    Birthday("🎂", Color(0xFFFFC2C2), R.string.ach_birthday, R.string.ach_birthday_desc),
    NightOwl("🌙", Color(0xFFAFA8E8), R.string.ach_night, R.string.ach_night_desc),
}

/** Lo que pasó en una partida, para decidir logros. */
data class GameSummary(
    val difficulty: Difficulty,
    val result: GameResult,
    val mods: GameMods,
    val fevers: Int,
    val dailyStreak: Int, // 0 si no era el reto del día (o se perdió)
)

object Achievements {
    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("achievements", Context.MODE_PRIVATE)

    fun unlocked(context: Context): Set<Achievement> {
        val names = prefs(context).getStringSet("unlocked", emptySet()).orEmpty()
        return Achievement.entries.filter { it.name in names }.toSet()
    }

    fun plays(context: Context): Int = prefs(context).getInt("plays", 0)

    private fun unlock(context: Context, earned: Set<Achievement>): List<Achievement> {
        val have = unlocked(context)
        val new = earned.filter { it !in have }.sortedBy { it.ordinal }
        if (new.isNotEmpty()) prefs(context).edit().putStringSet("unlocked", (have + new).map { it.name }.toSet()).apply()
        return new
    }

    /** Logros que se deducen de los récords (así cuentan también los de versiones anteriores). */
    fun syncFromRecords(context: Context): List<Achievement> {
        val songs = SongRepository.all(context)
        val records = songs.associateWith { s -> Difficulty.entries.mapNotNull { d -> GameRecords.get(context, s.path, d)?.let { d to it } } }
        val all = records.values.flatten()
        return unlock(
            context,
            buildSet {
                if (all.isNotEmpty()) add(Achievement.FirstLive)
                if (all.any { it.second.fullCombo }) add(Achievement.FullCombo)
                if (all.any { it.second.allPerfect }) add(Achievement.AllPerfect)
                if (all.any { it.second.rank == Rank.SS }) add(Achievement.RankSS)
                if (all.any { it.first == Difficulty.Expert }) add(Achievement.Expert)
                if (songs.isNotEmpty() && records.values.all { it.isNotEmpty() }) add(Achievement.AllSongs)
            },
        )
    }

    /** Se llama al terminar cada partida (no en práctica). Devuelve los logros nuevos. */
    fun onGameFinished(context: Context, game: GameSummary): List<Achievement> {
        val p = prefs(context)
        val plays = p.getInt("plays", 0) + 1
        val fails = p.getInt("fails", 0) + if (game.result.failed) 1 else 0
        p.edit().putInt("plays", plays).putInt("fails", fails).apply()
        val birthdayToday = Birthdays.upcoming(CharacterRepository.all(context), within = 0).isNotEmpty()
        return syncFromRecords(context) + unlock(context, earned(game, plays, fails, birthdayToday, LocalTime.now().hour))
    }

    internal fun earned(game: GameSummary, plays: Int, fails: Int, birthdayToday: Boolean, hour: Int): Set<Achievement> = buildSet {
        val r = game.result
        val cleared = !r.failed && !game.mods.noFail
        if (plays >= 10) add(Achievement.Plays10)
        if (plays >= 100) add(Achievement.Plays100)
        if (fails >= 10) add(Achievement.Fails10)
        if (r.maxCombo >= 100) add(Achievement.Combo100)
        if (r.maxCombo >= 300) add(Achievement.Combo300)
        if (game.fevers > 0) add(Achievement.Fever)
        if (cleared) {
            if (game.mods.mirror) add(Achievement.Mirror)
            if (game.mods.suddenDeath) add(Achievement.SuddenDeath)
            if (birthdayToday) add(Achievement.Birthday)
            if (hour < 5) add(Achievement.NightOwl)
        }
        if (game.dailyStreak >= 1) add(Achievement.Daily)
        if (game.dailyStreak >= 7) add(Achievement.Streak7)
    }
}
