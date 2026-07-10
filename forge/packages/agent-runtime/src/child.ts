#!/usr/bin/env node

import { runAgentChild } from "./pi-adapter.js";
import { PiCodingAgentAdapter } from "./pi-sdk-adapter.js";

runAgentChild(new PiCodingAgentAdapter({ cwd: process.cwd() }));
