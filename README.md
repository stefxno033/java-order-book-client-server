# Java Order Book Client/Server

University project developed in Java to simulate a client/server order book with concurrent request handling, order matching, persistence, and UDP notifications.

## Overview

The application manages a trading-style workflow with:

- user registration and login
- limit, market, and stop orders
- price history queries
- TCP communication for requests and replies
- UDP notifications for executed orders
- JSON-based persistence for users, orders, and execution history

## Tech stack

- Java
- TCP / UDP sockets
- Gson
- JSON
- ConcurrentHashMap
- PriorityBlockingQueue

## Repository contents

- `src/client/`: client-side request handling and UDP receiver
- `src/server/`: server logic, worker threads, and order book implementation
- `src/shared/`: shared data models and message structures
- `Relazione654222.pdf`: original university report

## Notes

- The source code is included as developed for the university project.
- External dependencies used by the original project are not managed through Maven or Gradle in this repository.
- The documentation report is written in Italian.
