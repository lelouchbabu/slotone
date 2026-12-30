# Cravebox snapshots

The Android app reads a local copy of Vendekin’s public machine listings from `app/src/main/assets/campus/cravebox-stock.json`. Each entry has a V-Pin, a UTC capture time, product names, prices in rupees and quantities. SlotOne displays the time in IST. Stock can change after capture. Vendekin handles current availability, pairing and payment.

Machine codes come from `app/src/main/assets/campus/cravebox-machines.json`. [FOSS Cell NITC](https://fosscellnitcalicut.github.io/dev-inductions-26-27/) identifies MBH2 as 124020. Other location labels are provisional. The personal-care and stationery assortment at 124005 suggests LH Stationery. Check the code on the physical machine. Product categories are inferred from names. Missing images use the vending machine illustration.

## Local rebuild

With Node 22 or newer and Chrome installed, run these commands at the project root.

```powershell
npm ci --prefix inventory --ignore-scripts
node --test inventory/menu.test.mjs
node inventory/refresh.mjs
```

The capture utility opens a separate Chrome profile, reads only the rendered public catalog and saves small product thumbnails. Set `CHROME_PATH` if Chrome is installed elsewhere. If the store changes format or fails to load, the utility leaves the previous JSON in place. Inspect the catalog, rerun the app tests and rebuild the APK to include new stock. No background updater or publication is configured.
