# W-9 Form & 1099 Tax Forms PDF (Android)

The Android app of [LLCformation.cc](https://llcformation.cc) that fills in five IRS forms: W-9, W-8BEN, 1099-NEC, SS-4 and 2553. Answer a few plain questions and get the IRS's own PDF, ready to sign. A W-9 can be signed with a finger. The iPhone app is [llcformation-forms-ios](https://github.com/founden-bot/llcformation-forms-ios).

- No account, no ads, no tracking, and no internet permission: the app cannot send what you type anywhere. Every build is checked for that.
- `app/src/main/assets/engine.js` is the website's own form filler, bundled. The app draws the questions it describes and hands the answers back.
- `app/src/main/assets/Forms` holds the blank forms as published on [irs.gov](https://www.irs.gov). LLCformation.cc is not a government agency and is not affiliated with the IRS.
- Every push is built by GitHub Actions. The workflow `screens` fills in forms on an emulator the way a person does and photographs each step.

## Fill one in without the app

| Form | Page |
| --- | --- |
| W-9, for a US person or company that gets paid | https://llcformation.cc/w-9-form |
| W-8BEN, for someone outside the US | https://llcformation.cc/w-8ben-form |
| 1099-NEC, for what you paid a freelancer | https://llcformation.cc/form-1099-nec |
| SS-4, for an EIN from outside the US | https://llcformation.cc/form-ss-4-generator |
| 2553, for an S corporation | https://llcformation.cc/form-2553 |
