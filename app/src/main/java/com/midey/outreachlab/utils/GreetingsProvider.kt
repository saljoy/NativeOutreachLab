package com.midey.outreachlab.utils

import java.util.Calendar
import kotlin.random.Random

object GreetingsProvider {
    private val morningGreetings = listOf(
        "Good morning, {name} ☀️ Ready to crush the outreach queue today?",
        "Rise and grind, {name}! Let's close some deals today.",
        "Morning coffee poured, {name} — let's send some magic.",
        "Good morning {name} — another day to build your empire.",
        "Sunrise hustle, {name} 🌅 Let's reach out to top leads.",
        "Early momentum, {name}! Your future clients are waiting.",
        "Good morning, {name} ☕ Consistency separates the good from the great.",
        "Morning check-in, {name}! Time to make connections happen.",
        "Good morning {name} — big goals require consistent outreach.",
        "Fresh day, fresh pipeline, {name} 🚀 Let's get to work.",
        "Top of the morning, {name}! Every send brings a new opportunity.",
        "Good morning, {name} — let's conquer the morning together!",
        "Bright start, {name}! One thoughtful email can change the whole week.",
        "Good morning, {name} ✨ Clear focus, clean copy, steady wins.",
        "Morning sprint begins now, {name} — let's warm up those inboxes.",
        "Good morning, {name}! High standards, real connections, zero fluff.",
        "Dawn patrol, {name} ☀️ Let's put your best work in front of decision-makers.",
        "Good morning, {name}! Today's pipeline is wide open for wins.",
        "New morning, fresh energy, {name} — let's stack solid sends.",
        "Good morning, {name} 🌟 Show up strong and let the results compound."
    )

    private val afternoonGreetings = listOf(
        "Good afternoon, {name} ⚡ The outreach momentum is real.",
        "Afternoon push, {name} — let's turn leads into replies.",
        "Good afternoon {name} — halfway through, time to accelerate!",
        "Midday powerhouse mode, {name} 💥 Keep pitching.",
        "Good afternoon, {name}! High energy, high conversions.",
        "Powering through the afternoon, {name}? You got this.",
        "Good afternoon {name} — your pipeline is growing every minute.",
        "Afternoon check-in, {name} 🎯 Time for the daily surge.",
        "Lunch is done, {name} — time to feed the inbox.",
        "Stay locked in this afternoon, {name} — consistency pays.",
        "Good afternoon, {name} — the replies will start rolling in.",
        "Afternoon hustle in full swing, {name} 🚀",
        "Good afternoon, {name}! Your drive is contagious — keep that momentum soaring!",
        "Afternoon power shift, {name} ⚡ The connections you build today change everything.",
        "Good afternoon, {name}! Look how much progress you've already made today.",
        "Keep shining this afternoon, {name} — greatness is built rep by rep!",
        "Good afternoon, {name} 🚀 You are in complete command of your pipeline today.",
        "Afternoon surge, {name}! Keep your foot firmly on the accelerator.",
        "Good afternoon, {name} — positive energy attracts high-value replies!",
        "You're unstoppable this afternoon, {name}! Let's close out that queue.",
        "Good afternoon, {name} 🎯 Precision, focus, and unstoppable optimism!",
        "Midday reminder, {name}: You are capable of achieving everything you set your mind to.",
        "Good afternoon, {name}! Turn every pitch into an undeniable proposition.",
        "Fuel up, {name} — the second half of today is going to be legendary!"
    )

    private val eveningGreetings = listOf(
        "Good evening, {name} 🌙 Ready to take that next step?",
        "Evening hustle, {name} — quiet hours bring big replies.",
        "Good evening {name} — closing out the day strong!",
        "Evening focus, {name} ✨ The grind speaks for itself.",
        "Good evening, {name}! Finishing today's targets like a pro.",
        "Golden hour outreach, {name} 🌇 Great things ahead.",
        "Good evening {name} — let's end today on a high note.",
        "Late afternoon into evening, {name} — keep that fire burning.",
        "Good evening, {name}! Be proud of every single step you took today.",
        "Evening glow, {name} 🌇 You poured genuine heart in today, and it shows!",
        "Good evening, {name}! Dedication like yours is rare and destined for success.",
        "Winding down with a win, {name} — that's how champions do it!",
        "Good evening, {name} ✨ Rest easy knowing you pushed your dreams forward today.",
        "Golden hour energy, {name} — closing strong is an art, and you're the master!",
        "Good evening, {name}! One last high-impact message to cap off a wonderful day.",
        "You showed up and delivered today, {name} — enjoy this evening feeling!"
    )

    private val nightGreetings = listOf(
        "Night owl mode activated, {name} 🦉",
        "Late night strides, {name} — champions work in the quiet hours.",
        "Burning the midnight oil, {name}? Respect the hustle.",
        "Late hours, high focus, {name} 🌌 Tomorrow will thank you.",
        "Quiet night, loud results coming, {name}.",
        "Stealth mode outreach, {name} — let's wrap up strong.",
        "Midnight mastermind, {name} 🌙 Quiet rooms build noisy empires.",
        "The stars are out, {name}, but nobody shines brighter than your ambition!",
        "Late night victory lap, {name} — your dedication is truly extraordinary.",
        "Night shift discipline, {name} — tomorrow's replies start tonight."
    )

    private val anytimeGreetings = listOf(
        "Welcome back, {name}! Every personalized message opens a new door.",
        "Locked in, {name} 🎯 Precision beats volume every single time.",
        "Keep stacking reps, {name} — today's sends are tomorrow's opportunities.",
        "Stay sharp, {name}! Clarity and relevance always win the inbox.",
        "One great email at a time, {name} 🚀 You've got the wheel.",
        "Momentum favors the consistent, {name} — keep the queue moving!",
        "Craft over noise, {name} ✨ Make every lead feel hand-picked.",
        "Pipeline in motion, {name} ⚡ Let's turn prospects into conversations.",
        "Zero distractions, pure execution, {name} — let's ship!",
        "Greatness is built in daily sprints, {name} 🏆 Keep pushing forward."
    )

    fun pickGreeting(userName: String, hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): String {
        val displayName = userName.trim().ifEmpty { "Champion" }
        val pool = when (hourOfDay) {
            in 5..11 -> morningGreetings + anytimeGreetings
            in 12..16 -> afternoonGreetings + anytimeGreetings
            in 17..21 -> eveningGreetings + anytimeGreetings
            else -> nightGreetings + anytimeGreetings
        }
        val selected = pool[Random.nextInt(pool.size)]
        return selected.replace("{name}", displayName)
    }
}
