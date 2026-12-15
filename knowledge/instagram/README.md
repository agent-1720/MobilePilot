# Instagram specialization dataset

This is a candidate feature catalog, NOT model weights or observed demonstrations. 417 candidate entries across 28 domains, including overlapping operations on different surfaces. All are unverified on-device. Some features are optional, regional, account-specific, deprecated or experimental.

- features.json: semantic feature inventory and source URLs.
- workflows.json: ten proposed workflow specifications for recording and evaluation.
- demonstration_schema.json: actual evidence capture contract.

## Training plan
1. Use a dedicated consenting test account and record installed app version, locale and layout variant. No credentials or personal content in dataset.
2. For each task, collect before/after screen images (redacted where needed), UI tree, action and actual result. Include failures, different initial screens and ambiguity. Keep original recordings local and review every export.
3. Build a semantic state graph only from verified transitions; retain variant and evidence provenance.
4. Evaluate retrieval-augmented planning first. Fine-tune a licensed open-weight vision-language model on verified demonstrations using supervised LoRA; split by workflow family/layout/account fixture and reserve untouched tests. No model chosen or trained in this commit.
5. Evaluate end-to-end success, wrong-target rate, completion claims, latency, interruption, recovery and restricted-action violations. Use sandbox test accounts; no automated publishing or messaging without review.

Reference: AndroidWorld (https://github.com/google-research/android_world) for goal-based evaluation; Meta public feature announcements listed in features.json for feature families. Feature routes are hypotheses, not official guaranteed paths.
