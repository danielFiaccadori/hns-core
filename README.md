<div align="center">
  <img alt="Hackers 'n Slashers logo" src="hackersandslashers/src/main/resources/logo.png" width="300" />
</div>

<div align="center">

![Java 21](https://img.shields.io/badge/Java-21-orange?style=flat&logo=coffeescript)
![Environment: Client & Server](https://img.shields.io/badge/Environment-Client%20%26%20Server-blue?style=flat)
![Beta](https://img.shields.io/badge/Status-Beta-yellow?style=flat)

</div>

## Hey there! Welcome to my mod's repository!

**Hackers 'n Slashers** is a mod focused on completely refactoring the combat system from Minecraft, adding stealth mechanics, custom mob behaviors, defense, weapon class system, and much more. It also uses a proprietary language called **HnScript** for some implementations and datapacks (currently, HnScript is inside the repository, as it was born from a feature inside Hackers 'n Slashers, but I'll move it to a separate repo)

## Contribution and guide

You can freely contribute to the mod, and any help is very appreciated <3

## How to Contribute

1. **Fork** the repository.
2. **Create a new branch** from `the most recent (beta or release) version` for your change (please, do not work directly on the base branch):
   - `fix/<short-description>` for bug fixes
   - `refactor/<short-description>` for refactors
   - `feat/<short-description>` for features
3. Make your changes and test them locally
4. Open a **Pull Request** pointing to the `same target branch` of this repository, explaining what changed and why

Just stay aware of some points to maintain the architecture pattern and the quality of the mod:

- I'll not merge new mechanics, the only things you're allowed to contribute are on the improvement of the existing features. New full mechanics should be suggested at [our Discord](https://discord.gg/ttGCd34uku) and discussed with the community
- Don't use copyrighted, or AI-created **assets** (images, sounds, etc) if you need to use them for improving the mod (for example, creating a new built-in weapon compatibility adding new sounds or trail textures). Prefer to use self-made, or free for commercial use assets. It is also very important to keep the mod visual and sound aesthetic while creating those assets
- Unfinished or disabled features should not be changed unless you contact me first. Those can be legacy features that will be either removed, or that I want to work on at another moment (and don't worry to ping me at our server if you have any question or need any help)

It is very important to maintain the quality of the code for its growth and maintenance, so prefer following strictly the current design and architecture pattern of methods and classes, and avoid complexity

## Hackers 'n Slashers and HnScript

<div align="center">
  <img alt="HnScript logo" src="hnscript/src/main/resources/logo.png" width="300" />
</div>

Hackers 'n Slashers uses HnScript to make it possible for datapack creators to change not only parameters of some allowed elements (annotated with `@HnsObject`), but also their logic and overall behavior, using event calls, storable values, etc

Also, there is a **VSCode extension** to help you with autocompletion and suggestions on HnScript, that I'll make available here soon

## How Hackers 'n Slashers architecture works, and how to find what you want to see (and also some HnScript implementations for reference)

The mod uses a manager/handler architecture, supported by multiple helper classes. In the majority of the repository, you can locate implementations like this(per example, in the stealth mechanic):

**Stealth Manager**: manages the center logic of the stealth system<br>
**Stealth Helper**: stores math and other helper methods to not bloat the manager class with calculation and math methods<br>
**Stealth Handler**: catches NeoForge events and delegates them to the manager classes<br>

## What I'm working on right now (for this beta 4)

- Preparing the path to transfer the original mob modifier behavior (as you can see it in *impl/combat/mechanics/ai/modifier*) to HnScript, to make it possible to change mob behavior parameters via scripts
- Creating assets for the vanilla weapons (such as abilities, animations, etc)
- Creating documentation (via wiki) for better understanding of how HnScript works

<br>
<div align="center">
Made with ❤ and ☕.
</div>

