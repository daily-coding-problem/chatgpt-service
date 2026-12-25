# ChatGPT Service

A Spring Boot service that exposes an API over ChatGPT.

## Checks

There are no hosted workflows. The merge check is Bellows, run after committing:

`bellows verify --repository daily-coding-problem/chatgpt-service --base origin/main --profile local`
(Maven build, then tests with the `test` profile, on Temurin 22 from the Flox environment).

No check calls OpenAI.
