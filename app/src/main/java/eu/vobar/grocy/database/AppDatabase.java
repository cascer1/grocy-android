/*
 * This file is part of Grocy Android.
 *
 * Grocy Android is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Grocy Android is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Grocy Android. If not, see http://www.gnu.org/licenses/.
 *
 * Copyright (c) 2020-2024 by Patrick Zedler and Dominic Zedler
 * Copyright (c) 2024-2025 by Patrick Zedler
 */

package eu.vobar.grocy.database;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.schedulers.Schedulers;
import eu.vobar.grocy.dao.ChoreDao;
import eu.vobar.grocy.dao.ChoreEntryDao;
import eu.vobar.grocy.dao.LocationDao;
import eu.vobar.grocy.dao.MealPlanEntryDao;
import eu.vobar.grocy.dao.MealPlanSectionDao;
import eu.vobar.grocy.dao.MissingItemDao;
import eu.vobar.grocy.dao.PendingProductBarcodeDao;
import eu.vobar.grocy.dao.PendingProductDao;
import eu.vobar.grocy.dao.ProductAveragePriceDao;
import eu.vobar.grocy.dao.ProductBarcodeDao;
import eu.vobar.grocy.dao.ProductDao;
import eu.vobar.grocy.dao.ProductGroupDao;
import eu.vobar.grocy.dao.ProductLastPurchasedDao;
import eu.vobar.grocy.dao.QuantityUnitConversionDao;
import eu.vobar.grocy.dao.QuantityUnitConversionResolvedDao;
import eu.vobar.grocy.dao.QuantityUnitDao;
import eu.vobar.grocy.dao.RecipeDao;
import eu.vobar.grocy.dao.RecipeFulfillmentDao;
import eu.vobar.grocy.dao.RecipeNestingDao;
import eu.vobar.grocy.dao.RecipePositionDao;
import eu.vobar.grocy.dao.RecipePositionResolvedDao;
import eu.vobar.grocy.dao.ServerDao;
import eu.vobar.grocy.dao.ShoppingListDao;
import eu.vobar.grocy.dao.ShoppingListItemDao;
import eu.vobar.grocy.dao.StockEntryDao;
import eu.vobar.grocy.dao.StockItemDao;
import eu.vobar.grocy.dao.StockLocationDao;
import eu.vobar.grocy.dao.StoreDao;
import eu.vobar.grocy.dao.StoredPurchaseDao;
import eu.vobar.grocy.dao.TaskCategoryDao;
import eu.vobar.grocy.dao.TaskDao;
import eu.vobar.grocy.dao.UserDao;
import eu.vobar.grocy.dao.UserfieldDao;
import eu.vobar.grocy.dao.VolatileItemDao;
import eu.vobar.grocy.model.Chore;
import eu.vobar.grocy.model.ChoreEntry;
import eu.vobar.grocy.model.Location;
import eu.vobar.grocy.model.MealPlanEntry;
import eu.vobar.grocy.model.MealPlanSection;
import eu.vobar.grocy.model.MissingItem;
import eu.vobar.grocy.model.PendingProduct;
import eu.vobar.grocy.model.PendingProductBarcode;
import eu.vobar.grocy.model.Product;
import eu.vobar.grocy.model.ProductAveragePrice;
import eu.vobar.grocy.model.ProductBarcode;
import eu.vobar.grocy.model.ProductGroup;
import eu.vobar.grocy.model.ProductLastPurchased;
import eu.vobar.grocy.model.QuantityUnit;
import eu.vobar.grocy.model.QuantityUnitConversion;
import eu.vobar.grocy.model.QuantityUnitConversionResolved;
import eu.vobar.grocy.model.Recipe;
import eu.vobar.grocy.model.RecipeFulfillment;
import eu.vobar.grocy.model.RecipeNesting;
import eu.vobar.grocy.model.RecipeNestingResolved;
import eu.vobar.grocy.model.RecipePosition;
import eu.vobar.grocy.model.RecipePositionResolved;
import eu.vobar.grocy.model.Server;
import eu.vobar.grocy.model.ShoppingList;
import eu.vobar.grocy.model.ShoppingListItem;
import eu.vobar.grocy.model.StockEntry;
import eu.vobar.grocy.model.StockItem;
import eu.vobar.grocy.model.StockLocation;
import eu.vobar.grocy.model.Store;
import eu.vobar.grocy.model.StoredPurchase;
import eu.vobar.grocy.model.Task;
import eu.vobar.grocy.model.TaskCategory;
import eu.vobar.grocy.model.User;
import eu.vobar.grocy.model.Userfield;
import eu.vobar.grocy.model.VolatileItem;
import eu.vobar.grocy.repository.MainRepository.OnVersionListener;

@Database(
    entities = {
        ShoppingList.class,
        ShoppingListItem.class,
        Product.class,
        ProductGroup.class,
        QuantityUnit.class,
        Store.class,
        Location.class,
        VolatileItem.class,
        MissingItem.class,
        QuantityUnitConversion.class,
        QuantityUnitConversionResolved.class,
        ProductBarcode.class,
        StockItem.class,
        StockLocation.class,
        Task.class,
        TaskCategory.class,
        ProductLastPurchased.class,
        ProductAveragePrice.class,
        PendingProduct.class,
        PendingProductBarcode.class,
        StoredPurchase.class,
        User.class,
        Chore.class,
        ChoreEntry.class,
        StockEntry.class,
        Server.class,
        Recipe.class,
        RecipeFulfillment.class,
        RecipePosition.class,
        RecipePositionResolved.class,
        RecipeNesting.class,
        MealPlanEntry.class,
        MealPlanSection.class,
        Userfield.class
    },
    views = {
        RecipeNestingResolved.class
    },
    version = 54
)
@TypeConverters({Converters.class})
public abstract class AppDatabase extends RoomDatabase {

  private static AppDatabase INSTANCE;

  public abstract ShoppingListDao shoppingListDao();

  public abstract ShoppingListItemDao shoppingListItemDao();

  public abstract ProductDao productDao();

  public abstract ProductGroupDao productGroupDao();

  public abstract QuantityUnitDao quantityUnitDao();

  public abstract StoreDao storeDao();

  public abstract LocationDao locationDao();

  public abstract VolatileItemDao volatileItemDao();

  public abstract MissingItemDao missingItemDao();

  public abstract QuantityUnitConversionDao quantityUnitConversionDao();

  public abstract QuantityUnitConversionResolvedDao quantityUnitConversionResolvedDao();

  public abstract ProductBarcodeDao productBarcodeDao();

  public abstract StockItemDao stockItemDao();

  public abstract StockLocationDao stockLocationDao();

  public abstract TaskDao taskDao();

  public abstract TaskCategoryDao taskCategoryDao();

  public abstract ProductLastPurchasedDao productLastPurchasedDao();

  public abstract ProductAveragePriceDao productAveragePriceDao();

  public abstract PendingProductDao pendingProductDao();

  public abstract PendingProductBarcodeDao pendingProductBarcodeDao();

  public abstract StoredPurchaseDao storedPurchaseDao();

  public abstract UserDao userDao();

  public abstract ChoreDao choreDao();

  public abstract ChoreEntryDao choreEntryDao();

  public abstract RecipeDao recipeDao();

  public abstract RecipeFulfillmentDao recipeFulfillmentDao();

  public abstract RecipePositionDao recipePositionDao();

  public abstract RecipePositionResolvedDao recipePositionResolvedDao();

  public abstract RecipeNestingDao recipeNestingDao();

  public abstract MealPlanEntryDao mealPlanEntryDao();

  public abstract MealPlanSectionDao mealPlanSectionDao();

  public abstract StockEntryDao stockEntryDao();

  public abstract UserfieldDao userfieldDao();

  public abstract ServerDao serverDao();

  public static AppDatabase getAppDatabase(Context context) {
    if (INSTANCE == null) {
      INSTANCE = Room.databaseBuilder(
          context.getApplicationContext(),
          AppDatabase.class,
          "app_database"
      ).fallbackToDestructiveMigration().build();
    }
    return INSTANCE;
  }

  public static void destroyInstance() {
    INSTANCE = null;
  }

  public void getVersion(OnVersionListener versionListener) {
    Single.fromCallable(() -> getOpenHelper().getReadableDatabase().getVersion())
        .subscribeOn(Schedulers.io())
        .observeOn(AndroidSchedulers.mainThread())
        .doOnSuccess(versionListener::onVersion)
        .onErrorComplete()
        .subscribe();
  }
}
