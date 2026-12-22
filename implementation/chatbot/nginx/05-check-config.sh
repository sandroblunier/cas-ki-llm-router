#!/bin/sh
# Klarer Abbruch statt 401 bei jeder Anfrage
if [ -z "$ROUTER_API_KEY" ]; then
  echo "ROUTER_API_KEY fehlt. Wert in chatbot/.env setzen (siehe .env.example)." >&2
  exit 1
fi
