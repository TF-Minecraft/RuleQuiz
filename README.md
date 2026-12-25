# RuleQuiz

> A short rules quiz new players pass before they can play on TF-Minecraft.

RuleQuiz runs on the Lobby server. A player starts it with `/rulequiz` and
answers each question in chat. Passing grants the `rulequiz.completed`
permission and applies any configured LuckPerms promotions. Wrong answers use
add strikes; reaching the limit fails the attempt, and strikes clear over time.

If a player leaves partway through, their attempt is kept until the Lobby
restarts. When they rejoin, their current question is shown again.

## Commands

| Command | Who | Does |
| --- | --- | --- |
| `/rulequiz` | Players | Start the quiz, or show the current question if one is running |
| `/rulequiz question` | Players | Show the current question again |
| `/rulequiz reset <player>` | `rulequiz.admin` | End the player's attempt and clear their strikes |
| `/rulequiz strikes <player>` | `rulequiz.admin` | Show the player's strikes and when the next one clears |
| `/rulequiz strikes <player> <give\|take\|set> <amount>` | `rulequiz.admin` | Change the player's strikes; reaching the limit fails a running attempt |
| `/rulequiz resetall confirm` | `rulequiz.admin` | Remove `rulequiz.completed` from every player |

A strike is one used mistake. Admin commands also work from the console.

## Configuration

`plugins/RuleQuiz/config.yml`:

| Key | Meaning |
| --- | --- |
| `amount` | Questions asked per attempt, picked at random from `questions` |
| `refill-hours` | Hours for one strike to clear |
| `max-mistakes` | Strikes that fail an attempt (default 3) |
| `questions` | Each entry has a `question` and a list of accepted `answers` (capitals, extra spaces and a closing `.`, `,` or `!` are ignored). Questions get the prompt colour by themselves; `<error>not</error>` and the other palette tags highlight a word |
| `promotions` | Optional list of `from`/`to` permission nodes swapped on completion |

Mistake counts are stored in `plugins/RuleQuiz/mistakes.json`. If that file cannot
be read at startup, it is renamed to `mistakes.json.unreadable-<time>` and the quiz
starts with no strikes.

## License

Copyright (c) 2026 TF-Minecraft contributors.

TF-Minecraft-authored material in this repository is licensed under the
[Artistic License 2.0](LICENSE). Third-party dependencies and bundled material
retain their own licenses.
