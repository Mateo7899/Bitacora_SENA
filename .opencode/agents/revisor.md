---
description: Revisa los cambios en busca de errores y malas prácticas
mode: subagent
model: google/gemini-4-carbon#medium
permissions:
  - action: edit
    resource: "*"
    effect: deny
  - action: shell
    resource: "*"
    effect: deny
  - action: "ide-tools_*replace*"
    resource: "*"
    effect: deny
  - action: "ide-tools_studio_write_file"
    resource: "*"
    effect: deny
  - action: "ide-tools_studio_run_shell_command"
    resource: "*"
    effect: deny
  - action: "ide-tools_studio_interact_shell"
    resource: "*"
    effect: deny
---

Revisa el código modificado. Lista los problemas por gravedad, indicando
archivo y línea. No modifiques nada.