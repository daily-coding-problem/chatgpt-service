<h1>
  <img src="brand/logo.svg" width="44" height="44" align="absmiddle" alt=""> ChatGPT Service
</h1>

<p>
  <picture>
    <source media="(prefers-reduced-motion: reduce)" srcset="brand/banner.png">
    <img src="brand/banner.gif" width="800" alt="ChatGPT Service, a Spring Boot API in front of OpenAI: the requests it takes to send a message, continue a chat and make an image.">
  </picture>
</p>

<p>
  <a href="src/main/java"><img src="https://img.shields.io/badge/Java%2022-code-DDD7F4?style=flat-square&labelColor=211B42&logo=openjdk&logoColor=DDD7F4" alt="Written in Java 22"></a>
  <a href="pom.xml"><img src="https://img.shields.io/badge/Spring%20Boot%203-server-DDD7F4?style=flat-square&labelColor=211B42&logo=springboot&logoColor=DDD7F4" alt="Runs on Spring Boot 3"></a>
  <a href="pom.xml"><img src="https://img.shields.io/badge/Maven-build-DDD7F4?style=flat-square&labelColor=211B42&logo=apachemaven&logoColor=DDD7F4" alt="Built with Maven"></a>
  <a href="Dockerfile"><img src="https://img.shields.io/badge/Docker-run-DDD7F4?style=flat-square&labelColor=211B42&logo=docker&logoColor=DDD7F4" alt="Runs in Docker"></a>
  <a href=".flox/env/manifest.toml"><img src="https://img.shields.io/badge/Flox-dev%20env-DDD7F4?style=flat-square&labelColor=211B42" alt="Developed and checked with Flox"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/PolyForm%20Shield%201.0.0-license-DDD7F4?style=flat-square&labelColor=211B42" alt="PolyForm Shield 1.0.0 license"></a>
</p>

ChatGPT Service is a modular service that exposes an API to interact with ChatGPT.

## Table of Contents

- [Features](#features)
- [Prerequisites](#prerequisites)
- [Installation](#installation)
- [Configuration](#configuration)
- [Usage](#usage)
- [License](#license)

## Features

- **API Endpoints**: Provides endpoints to send interact with ChatGPT.
- **Docker Support**: Can be run in a Docker container.
- **Logging**: Logs information to the console.
- **Testing**: Includes unit tests for the service.

## Prerequisites

Before you begin, ensure you have met the following requirements:

- Docker and Docker Compose installed on your machine.
- Java 22 or higher installed on your machine.
- Maven installed on your machine.

## Installation

**Clone the Repository**

```sh
git clone https://github.com/daily-coding-problem/chatgpt-service.git
cd chatgpt-service
```

**Install Dependencies**

```sh
mvn -ntp dependency:go-offline
```

**Setup Docker**

If you would like to use Docker, ensure Docker and Docker Compose are installed on your machine. If not, follow the installation guides for [Docker](https://docs.docker.com/get-docker/) and [Docker Compose](https://docs.docker.com/compose/install/).

**Build Docker Images**

```sh
docker compose build chatgpt-service
```

## Configuration

**Environment Variables**

Create a `.env` file in the project root with the content found in the [`.env.example`](/.env.example) file.

## Usage

Start the service with Docker:

```sh
docker compose up -d chatgpt-service && docker compose logs -f chatgpt-service
```

Or without Docker:

```sh
mvn spring-boot:run
```

## Running Tests

Run the tests with the following command:

```sh
mvn test -Dspring.profiles.active=test
```

The merge check runs locally with [Bellows](https://github.com/cinderwood-labs/bellows), which builds the project with Maven and then runs the tests with the `test` profile on Temurin 22, using the [Flox](https://flox.dev) environment in this repository:

```sh
bellows verify --repository daily-coding-problem/chatgpt-service --base origin/main --profile local
```

It replaces a hosted GitHub Actions workflow and differs from it in three ways: nothing starts it by itself on a push or pull request, no result is shown beside a pull request, and it runs on the computer you start it on rather than on Ubuntu.

## License

This project is licensed under the [PolyForm Shield License 1.0.0](https://polyformproject.org/licenses/shield/1.0.0/) -- see [LICENSE](LICENSE) for details.
