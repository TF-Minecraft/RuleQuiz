# RuleQuiz

> A short rules quiz new players pass before they can play on TF-Minecraft.

RuleQuiz runs on the Lobby server. A player starts it with `/rulequiz` and
answers each question in chat. Passing grants the `rulequiz.completed`
permission and applies any configured LuckPerms promotions. Wrong answers use
up a limited number of allowed mistakes, which refill over time.

## Configuration

`plugins/RuleQuiz/config.yml`:

| Key | Meaning |
| --- | --- |
| `amount` | Questions asked per attempt, picked at random from `questions` |
| `refill-hours` | Hours for one used mistake to refill |
| `questions` | Each entry has a `question` and a list of accepted `answers` (case-insensitive) |
| `promotions` | Optional list of `from`/`to` permission nodes swapped on completion |

Mistake counts are stored in `plugins/RuleQuiz/mistakes.json`.

## License

Copyright (c) 2026 TF-Minecraft contributors.

TF-Minecraft-authored material in this repository is licensed under the
[Artistic License 2.0](LICENSE). Third-party dependencies and bundled material
retain their own licenses.
