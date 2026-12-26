package com.parlourcards.model

import com.parlourcards.resources.Res
import com.parlourcards.resources.img_rival_captain_1797222828736
import com.parlourcards.resources.img_rival_duchess_1797222828540
import com.parlourcards.resources.img_rival_professor_1797222827787
import com.parlourcards.resources.img_thumb_crazy_eights
import com.parlourcards.resources.img_thumb_cribbage
import com.parlourcards.resources.img_thumb_gin_rummy
import com.parlourcards.resources.img_thumb_go_fish
import com.parlourcards.resources.img_thumb_spades
import com.parlourcards.resources.img_thumb_war
import org.jetbrains.compose.resources.DrawableResource

enum class CardGameType(
    val id: String,
    val title: String,
    val subtitle: String,
    val tagline: String,
    val category: String,
    val estimatedMinutes: String,
    val deckDescriptor: String,
    val thumbnailRes: DrawableResource
) {
    CRAZY_EIGHTS(
        id = "crazy_eights",
        title = "Crazy Eights",
        subtitle = "Wild Suit Shedding",
        tagline = "Match rank or suit, drop wild 8s & empty your hand",
        category = "Shedding Classic",
        estimatedMinutes = "3–5 min",
        deckDescriptor = "52-Card Deck",
        thumbnailRes = Res.drawable.img_thumb_crazy_eights
    ),
    GO_FISH(
        id = "go_fish",
        title = "Go Fish",
        subtitle = "Four-of-a-Kind Books",
        tagline = "Deduce rival ranks, raid their hand & complete books",
        category = "Classic Parlour",
        estimatedMinutes = "4–6 min",
        deckDescriptor = "7-Card Deal",
        thumbnailRes = Res.drawable.img_thumb_go_fish
    ),
    WAR(
        id = "war",
        title = "War",
        subtitle = "Royal Card Battle",
        tagline = "Flip high cards, clash on ties & sweep 3-card War stakes",
        category = "Classic Duel",
        estimatedMinutes = "3–6 min",
        deckDescriptor = "26-Card Split",
        thumbnailRes = Res.drawable.img_thumb_war
    ),
    SPADES(
        id = "spades",
        title = "Spades",
        subtitle = "Trump Trick-Taking",
        tagline = "Bid your tricks, break Spades & command the table",
        category = "Trick-Taking",
        estimatedMinutes = "5–8 min",
        deckDescriptor = "13-Card Hand",
        thumbnailRes = Res.drawable.img_thumb_spades
    ),
    GIN_RUMMY(
        id = "gin_rummy",
        title = "Gin Rummy",
        subtitle = "Melds, Runs & Knock",
        tagline = "Build sets & runs, trim deadwood & knock for Gin",
        category = "Meld Classic",
        estimatedMinutes = "6–10 min",
        deckDescriptor = "10-Card Hand",
        thumbnailRes = Res.drawable.img_thumb_gin_rummy
    ),
    CRIBBAGE(
        id = "cribbage",
        title = "Cribbage",
        subtitle = "Pegging to 31 & 15s",
        tagline = "Feed the crib, peg pairs & runs on a walnut board",
        category = "Grand Classic",
        estimatedMinutes = "6–10 min",
        deckDescriptor = "61-Pt Sprint",
        thumbnailRes = Res.drawable.img_thumb_cribbage
    )
}

enum class Difficulty(val label: String, val depthLabel: String) {
    NOVICE("Novice", "Relaxed & forgiving"),
    CLUB("Club", "Sharp parlour regular"),
    MASTER("Master", "Card-counting tactician")
}

enum class PlayMode(val label: String) {
    VS_RIVAL("vs. Rival"),
    PASS_AND_PLAY("Pass & Play")
}

enum class RivalId(
    val id: String,
    val displayName: String,
    val shortName: String,
    val title: String,
    val signatureGame: CardGameType,
    val defaultDifficulty: Difficulty,
    val bio: String,
    val portraitRes: DrawableResource,
    val greetings: List<String>,
    val playerGoodMoveQuips: List<String>,
    val rivalGoodMoveQuips: List<String>,
    val thinkingQuips: List<String>,
    val hintQuips: List<String>,
    val rivalWinQuips: List<String>,
    val playerWinQuips: List<String>,
    val drawQuips: List<String>
) {
    CAPTAIN(
        id = "captain",
        displayName = "Capt. Redbeard",
        shortName = "Redbeard",
        title = "Jovial Sea Dog",
        signatureGame = CardGameType.GO_FISH,
        defaultDifficulty = Difficulty.NOVICE,
        bio = "A hearty retired navigator who mastered every deck game by brass lantern light across the seven seas.",
        portraitRes = Res.drawable.img_rival_captain_1797222828736,
        greetings = listOf(
            "Ahoy! Cut the deck and pull up a chair—let's deal!",
            "Steady as she goes—freshly shuffled cards and fair winds!",
            "Nothing beats a warm lantern and a lively hand of cards."
        ),
        playerGoodMoveQuips = listOf(
            "Blimey! Plucked that right out of my sails!",
            "Ha! You've got a sharp eye on the discard pile!",
            "Well played, matey—that card shook my timbers!"
        ),
        rivalGoodMoveQuips = listOf(
            "Har! Full steam ahead with this play!",
            "Had that card tucked up my sleeve—metaphorically!",
            "Watch the starboard flank—here snaps a beauty!"
        ),
        thinkingQuips = listOf(
            "Fanning through me hand...",
            "Scanning the discards...",
            "Let's see which suit the wind favors..."
        ),
        hintQuips = listOf(
            "Need a lighthouse beacon? Try playing that glowing card!",
            "I'd chart a course straight to that highlighted play, matey."
        ),
        rivalWinQuips = listOf(
            "Victory! Tea's on the captain—care for another deal?",
            "Smooth sailing to the final card! Shall we shuffle again?"
        ),
        playerWinQuips = listOf(
            "You cleaned out my hand fair and square! Tip of the cap!",
            "Splendidly played! You've outfoxed an old sea captain!"
        ),
        drawQuips = listOf(
            "Dead calm! An even split across the felt.",
            "Honors even, friend! Another deal to break the tie?"
        )
    ),
    DUCHESS(
        id = "duchess",
        displayName = "Lady Evelyn",
        shortName = "Evelyn",
        title = "Parlour Tactician",
        signatureGame = CardGameType.GIN_RUMMY,
        defaultDifficulty = Difficulty.CLUB,
        bio = "Undefeated three winters running at the Grand Drawing Room. Sharp memory, sharper melds.",
        portraitRes = Res.drawable.img_rival_duchess_1797222828540,
        greetings = listOf(
            "Delightful—the tea is poured and the deck is cut.",
            "I do hope you've brought your finest card sense tonight.",
            "Let us see if you can read my hand this evening."
        ),
        playerGoodMoveQuips = listOf(
            "Oh, how clever! I nearly counted you out of that suit.",
            "Bravo—an unexpectedly bold play!",
            "Impressive poise. Now I must count every discard."
        ),
        rivalGoodMoveQuips = listOf(
            "A rather tidy card, wouldn't you agree?",
            "Everything falls neatly into sequence.",
            "Mind what you discard—I remember every card."
        ),
        thinkingQuips = listOf(
            "Weighing the odds...",
            "Considering an elegant discard...",
            "One moment, darling..."
        ),
        hintQuips = listOf(
            "If I held your hand, I'd look closely at that glowing card.",
            "A small parlour courtesy—try that line of play."
        ),
        rivalWinQuips = listOf(
            "Game and elegance! Care to try your luck on the next deal?",
            "A lovely hand. The parlour silver stays on my mantel."
        ),
        playerWinQuips = listOf(
            "Well! Color me thoroughly outplayed. Magnificently dealt!",
            "A brilliant triumph—you've earned my utmost respect."
        ),
        drawQuips = listOf(
            "A poised draw. Equally matched card sharks!",
            "Neither of us gave an inch—how thrilling!"
        )
    ),
    PROFESSOR(
        id = "professor",
        displayName = "Prof. Barnaby",
        shortName = "Barnaby",
        title = "Grandmaster Scholar",
        signatureGame = CardGameType.CRIBBAGE,
        defaultDifficulty = Difficulty.MASTER,
        bio = "Author of seven volumes on probability and Parlour classics. Speaks gently, counts every card.",
        portraitRes = Res.drawable.img_rival_professor_1797222827787,
        greetings = listOf(
            "Splendid! Nothing sharpens the intellect like a classic deck.",
            "Adjusting my spectacles—fifteen-two, let the cards fall!",
            "Every classic card game is pure combinatorics. Your play."
        ),
        playerGoodMoveQuips = listOf(
            "Fascinating! Straight out of Parlour's 1894 compendium!",
            "Aha! A textbook card play—well calculated!",
            "My word, that complicates my count delightfully!"
        ),
        rivalGoodMoveQuips = listOf(
            "Observe how probability governs the late deck.",
            "A quiet play, yet it carries considerable weight.",
            "Just as expected value suggests—your reply should be instructive."
        ),
        thinkingQuips = listOf(
            "Calculating card distributions...",
            "Stroking my mustache in thought...",
            "Counting remaining trumps and fifteens..."
        ),
        hintQuips = listOf(
            "A scholar's tip: examine the highlighted card carefully.",
            "Consider this candidate play—it optimizes your hand."
        ),
        rivalWinQuips = listOf(
            "A most illuminating hand! Shall we shuffle another round?",
            "The classics reward patience and counting. Care for a rematch?"
        ),
        playerWinQuips = listOf(
            "Extraordinary! I must record that hand in my notebook!",
            "Masterfully played! The student has outcounted the professor!"
        ),
        drawQuips = listOf(
            "Perfect equilibrium—an academic draw!",
            "Neither side could tip the score. Bravo!"
        )
    );

    companion object {
        fun fromId(id: String): RivalId = entries.find { it.id == id } ?: DUCHESS
    }
}

enum class MatchOutcome {
    ONGOING,
    PLAYER_ONE_WIN,
    PLAYER_TWO_WIN,
    DRAW
}

data class SessionTally(
    val wins: Int = 0,
    val draws: Int = 0,
    val losses: Int = 0
) {
    val played: Int get() = wins + draws + losses
}

data class RuleSection(
    val heading: String,
    val body: String
)

data class GameRulebook(
    val game: CardGameType,
    val objective: String,
    val sections: List<RuleSection>,
    val parlorTip: String
)

object ParlorRulebooks {
    fun forGame(game: CardGameType): GameRulebook = when (game) {
        CardGameType.CRAZY_EIGHTS -> GameRulebook(
            game = game,
            objective = "Be the first player to shed every card from your hand.",
            sections = listOf(
                RuleSection("Matching Cards", "Play any card from your hand that matches either the active suit or the rank of the top discard card."),
                RuleSection("Wild Eights", "An 8 of any suit can be played on any turn! Playing an 8 opens the brass suit selector so you can declare the next active suit."),
                RuleSection("Drawing from Stock", "If you have no legal card, tap the Stock pile to draw. When the stock empties, the discard pile automatically reshuffles into a fresh stock.")
            ),
            parlorTip = "Save your Wild Eights for emergencies or to swing the table into your longest suit right before going out."
        )
        CardGameType.GO_FISH -> GameRulebook(
            game = game,
            objective = "Collect the most 4-of-a-kind Books (all four suits of one rank) by the time all cards are claimed.",
            sections = listOf(
                RuleSection("Fishing for Ranks", "Tap any card in your hand to ask your opponent for all cards of that rank. If they hold any, they hand them all over and you go again!"),
                RuleSection("Go Fish!", "If your opponent has none of that rank, they call 'Go Fish!' and you draw one card from the center pond. Drawing the exact rank you asked for earns an immediate bonus turn!"),
                RuleSection("Laying Books", "Whenever you hold all four cards of the same rank, they automatically lay down as a gilded Book worth 1 point.")
            ),
            parlorTip = "Pay close attention to ranks your rival asks for—they must hold at least one card of that rank, so raid them right back!"
        )
        CardGameType.WAR -> GameRulebook(
            game = game,
            objective = "Capture all 52 cards from your opponent by winning head-to-head card battles and high-stakes Wars.",
            sections = listOf(
                RuleSection("Battle Flips", "The 52-card deck is split evenly (26 cards each), Aces high. Tap Flip Card to snap the top card from both decks onto the baize duel mat—the higher rank sweeps both cards."),
                RuleSection("Declaring War", "When both flipped cards share the exact same rank, WAR is declared! Each player lays 3 face-down bounty cards and flips a 4th face-up champion. The higher champion sweeps the entire stakes pile."),
                RuleSection("Double War & Reshuffling", "A second tie triggers a dramatic Double War with even richer spoils. Whenever your draw stack empties, your won pile automatically shuffles back into play.")
            ),
            parlorTip = "Use Skirmish ×5 to breeze through brisk exchanges—it automatically halts the instant a dramatic War breaks out!"
        )
        CardGameType.SPADES -> GameRulebook(
            game = game,
            objective = "Outscore your opponent over a 13-trick parlour hand by accurately bidding and winning tricks with Spades as permanent trump.",
            sections = listOf(
                RuleSection("Bidding", "Before the first trick, inspect your 13-card hand and bid how many tricks (1–10) you expect to win. Meeting your bid scores 10 × bid plus 1 point per overtrick; falling short costs 10 × bid."),
                RuleSection("Following Suit & Trump", "You must follow the led suit if you hold it. If void in the led suit, you may trump with a Spade or discard another suit. Highest Spade (or highest card of the led suit) wins the trick."),
                RuleSection("Breaking Spades", "You cannot lead a Spade until a Spade has been played to trump another suit—or you hold only Spades.")
            ),
            parlorTip = "Count high Spades and side-suit Aces when bidding; short suits let you ruff early with low Spades!"
        )
        CardGameType.GIN_RUMMY -> GameRulebook(
            game = game,
            objective = "Arrange your 10 cards into Sets (3–4 of a kind) and Runs (3+ consecutive same-suit cards) to minimize unmatched Deadwood and Knock or declare Gin!",
            sections = listOf(
                RuleSection("Draw & Discard", "Each turn, draw either the face-up top Discard card or a blind card from the Stock, then discard 1 card from your hand. Melds are automatically grouped and highlighted."),
                RuleSection("Knocking & Gin", "When your best discard leaves 10 or fewer Deadwood points (A=1, 2–10=face, J/Q/K=10), tap Knock (or Gin at 0 deadwood!) to end the hand."),
                RuleSection("Scoring & Undercuts", "Gin scores a +25 bonus plus opponent's deadwood. On a Knock, the defender may lay off deadwood onto the knocker's melds; if the defender's remaining deadwood is equal or lower, they score a +25 Undercut!")
            ),
            parlorTip = "Keep middle connectors like 5-6-7 early—they can grow into runs in two directions—and discard isolated face cards unless they pair up quickly."
        )
        CardGameType.CRIBBAGE -> GameRulebook(
            game = game,
            objective = "Be the first player to peg 61 points around the walnut Cribbage board across Pegging plays and Show hand counts.",
            sections = listOf(
                RuleSection("The Crib & Cut", "Each player receives 6 cards and discards 2 face-down to the Dealer's Crib. A Starter card is cut from the deck (if it's a Jack, Dealer immediately pegs 2 for 'His Heels'!)."),
                RuleSection("Pegging to 31", "Alternate playing cards without pushing the running count past 31. Peg 2 pts for hitting 15 or 31, 2/6/12 for pairs/3-of-a-kind/4-of-a-kind, 1 pt per card in a 3+ run, and 1 pt for last card ('Go')."),
                RuleSection("The Show", "After all cards are pegged, Non-Dealer's 4-card hand + Starter scores first, then Dealer's hand, then Dealer's Crib! Score 15s (2 pts), pairs (2 pts), runs, flushes, and Nobs (Jack matching Starter suit = 1 pt).")
            ),
            parlorTip = "Never lead a 5 during pegging—tens and face cards are everywhere and hand your rival an instant fifteen-two!"
        )
    }
}
