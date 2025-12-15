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

package eu.vobar.grocy.viewmodel;

import android.app.Application;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.preference.PreferenceManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import org.json.JSONObject;
import eu.vobar.grocy.Constants;
import eu.vobar.grocy.Constants.ARGUMENT;
import eu.vobar.grocy.Constants.SETTINGS.STOCK;
import eu.vobar.grocy.Constants.SETTINGS_DEFAULT;
import eu.vobar.grocy.R;
import eu.vobar.grocy.api.GrocyApi;
import eu.vobar.grocy.api.GrocyApi.ENTITY;
import eu.vobar.grocy.form.FormDataRecipeEditIngredientEdit;
import eu.vobar.grocy.fragment.RecipeEditIngredientEditFragmentArgs;
import eu.vobar.grocy.fragment.bottomSheetDialog.InputProductBottomSheet;
import eu.vobar.grocy.helper.DownloadHelper;
import eu.vobar.grocy.model.Event;
import eu.vobar.grocy.model.InfoFullscreen;
import eu.vobar.grocy.model.Product;
import eu.vobar.grocy.model.ProductBarcode;
import eu.vobar.grocy.model.ProductDetails;
import eu.vobar.grocy.model.QuantityUnit;
import eu.vobar.grocy.model.QuantityUnitConversionResolved;
import eu.vobar.grocy.model.Recipe;
import eu.vobar.grocy.model.RecipePosition;
import eu.vobar.grocy.repository.RecipeEditRepository;
import eu.vobar.grocy.util.ArrayUtil;
import eu.vobar.grocy.util.GrocycodeUtil;
import eu.vobar.grocy.util.NumUtil;
import eu.vobar.grocy.util.PrefsUtil;
import eu.vobar.grocy.util.QuantityUnitConversionUtil;
import eu.vobar.grocy.util.VersionUtil;

public class RecipeEditIngredientEditViewModel extends BaseViewModel {

  private static final String TAG = RecipeEditIngredientEditViewModel.class.getSimpleName();

  private final SharedPreferences sharedPrefs;
  private final DownloadHelper dlHelper;
  private final GrocyApi grocyApi;
  private final RecipeEditRepository repository;
  private final FormDataRecipeEditIngredientEdit formData;
  private final RecipeEditIngredientEditFragmentArgs args;

  private final MutableLiveData<Boolean> isLoadingLive;
  private final MutableLiveData<InfoFullscreen> infoFullscreenLive;

  private List<Product> products;
  private List<ProductBarcode> productBarcodes;
  private HashMap<Integer, QuantityUnit> quantityUnitHashMap;
  private List<QuantityUnitConversionResolved> unitConversions;

  private final boolean debug;
  private final boolean isActionEdit;

  public RecipeEditIngredientEditViewModel(
      @NonNull Application application,
      @NonNull RecipeEditIngredientEditFragmentArgs startupArgs
  ) {
    super(application);

    sharedPrefs = PreferenceManager.getDefaultSharedPreferences(getApplication());
    debug = PrefsUtil.isDebuggingEnabled(sharedPrefs);

    isLoadingLive = new MutableLiveData<>(false);
    dlHelper = new DownloadHelper(application, TAG, isLoadingLive::setValue, getOfflineLive());
    grocyApi = new GrocyApi(application);
    repository = new RecipeEditRepository(application);
    formData = new FormDataRecipeEditIngredientEdit(application, sharedPrefs, startupArgs);
    args = startupArgs;
    isActionEdit = startupArgs.getAction().equals(Constants.ACTION.EDIT);
    infoFullscreenLive = new MutableLiveData<>();
  }

  public FormDataRecipeEditIngredientEdit getFormData() {
    return formData;
  }

  public void loadFromDatabase(boolean downloadAfterLoading) {
    repository.loadFromDatabase(data -> {
      this.products = data.getProducts();
      this.productBarcodes = data.getProductBarcodes();
      this.quantityUnitHashMap = ArrayUtil.getQuantityUnitsHashMap(data.getQuantityUnits());
      this.unitConversions = data.getQuantityUnitConversionsResolved();

      if (downloadAfterLoading) {
        downloadData(false);
      } else {
        formData.getProductsLive().setValue(Product.getActiveProductsOnly(products));
        fillWithRecipeIfNecessary();
      }
    }, error -> onError(error, TAG));
  }

  public void downloadData(boolean forceUpdate) {
    if (isOffline()) { // skip downloading
      isLoadingLive.setValue(false);
      return;
    }

    dlHelper.updateData(
        updated -> {
          if (updated) {
            loadFromDatabase(false);
          } else {
            formData.getProductsLive().setValue(Product.getActiveProductsOnly(products));
            fillWithRecipeIfNecessary();
          }
        },
        error -> onError(error, TAG),
        forceUpdate,
        false,
        Product.class,
        ProductBarcode.class,
        QuantityUnit.class,
        QuantityUnitConversionResolved.class
    );
  }

  public void setProduct(int productId, ProductBarcode barcode, ProductLoadedListener productLoadedListener) {
    Runnable onQueueEmptyListener = () -> {
      ProductDetails productDetails = formData.getProductDetailsLive().getValue();
      assert productDetails != null;
      Product product = productDetails.getProduct();

      formData.getProductDetailsLive().setValue(productDetails);
      formData.getProductNameLive().setValue(product.getName());

      HashMap<QuantityUnit, Double> unitFactors = QuantityUnitConversionUtil.getUnitFactors(
          quantityUnitHashMap,
          unitConversions,
          product,
          VersionUtil.isGrocyServerMin400(sharedPrefs)
      );
      formData.getQuantityUnitsFactorsLive().setValue(unitFactors);
      formData.getQuantityUnitStockLive().setValue(
          quantityUnitHashMap.get(product.getQuIdStockInt())
      );

      if (productLoadedListener != null) {
        productLoadedListener.onProductLoaded(product, unitFactors);
      }

      if (formData.getQuantityUnitLive().getValue() == null) {
        formData.setQuantityUnit(productDetails.getQuantityUnitStock());
      }
      String amount = formData.getAmountLive().getValue();
      if (amount == null || amount.isEmpty()) {
        formData.getAmountLive().setValue(String.valueOf(1));
      }
      String priceFactor = formData.getPriceFactorLive().getValue();
      if (priceFactor == null || priceFactor.isEmpty()) {
        formData.getPriceFactorLive().setValue(String.valueOf(1));
      }

      formData.isProductNameValid();
    };

    dlHelper.newQueue(
        updated -> onQueueEmptyListener.run(),
        error -> showMessageAndContinueScanning(getString(R.string.error_no_product_details))
    ).append(
        ProductDetails.getProductDetails(
            dlHelper,
            productId,
            productDetails -> formData.getProductDetailsLive().setValue(productDetails)
        )
    ).start();
  }

  public void onBarcodeRecognized(String barcode) {
    if (formData.getProductDetailsLive().getValue() != null) {
      formData.getBarcodeLive().setValue(barcode);
      return;
    }
    Product product = null;
    GrocycodeUtil.Grocycode grocycode = GrocycodeUtil.getGrocycode(barcode);
    if (grocycode != null && grocycode.isProduct()) {
      product = Product.getProductFromId(products, grocycode.getObjectId());
      if (product == null) {
        showMessageAndContinueScanning(R.string.msg_not_found);
        return;
      }
    } else if (grocycode != null) {
      showMessageAndContinueScanning(R.string.error_wrong_grocycode_type);
      return;
    }
    ProductBarcode productBarcode = null;
    if (product == null) {
      for (ProductBarcode code : productBarcodes) {
        if (code.getBarcode().equals(barcode)) {
          productBarcode = code;
          product = Product.getProductFromId(products, code.getProductIdInt());
        }
      }
    }
    if (product != null) {
      setProduct(product.getId(), productBarcode, null);
    } else {
      Bundle bundle = new Bundle();
      bundle.putString(ARGUMENT.BARCODE, barcode);
      sendEvent(Event.CHOOSE_PRODUCT, bundle);
    }
  }

  public void checkProductInput() {
    formData.isProductNameValid();
    String input = formData.getProductNameLive().getValue();
    if (input == null || input.isEmpty()) {
      return;
    }
    Product product = Product.getProductFromName(products, input);

    GrocycodeUtil.Grocycode grocycode = GrocycodeUtil.getGrocycode(input.trim());
    if (grocycode != null && grocycode.isProduct()) {
      product = Product.getProductFromId(products, grocycode.getObjectId());
      if (product == null) {
        showMessageAndContinueScanning(R.string.msg_not_found);
        return;
      }
    } else if (grocycode != null) {
      showMessageAndContinueScanning(R.string.error_wrong_grocycode_type);
      return;
    }

    if (product == null) {
      for (ProductBarcode code : productBarcodes) {
        if (code.getBarcode().equals(input.trim())) {
          product = Product.getProductFromId(products, code.getProductIdInt());
          break;
        }
      }
      if (product != null) {
        setProduct(product.getId(), null, null);
        return;
      }
    }

    ProductDetails currentProductDetails = formData.getProductDetailsLive().getValue();
    Product currentProduct = currentProductDetails != null
            ? currentProductDetails.getProduct() : null;
    if (currentProduct != null && product != null && currentProduct.getId() == product.getId()) {
      return;
    }

    if (product != null) {
      setProduct(product.getId(), null, null);
    } else {
      showInputProductBottomSheet(input);
    }
  }

  public void saveEntry() {
    if (!formData.isFormValid()) {
      showMessage(R.string.error_missing_information);
      return;
    }

    RecipePosition recipePosition = null;
    if (isActionEdit) {
      recipePosition = args.getRecipePosition();
    }
    recipePosition = formData.fillRecipePosition(recipePosition);

    Recipe recipe = args.getRecipe();
    if (recipe != null) {
      recipePosition.setRecipeId(recipe.getId());
    }

    JSONObject jsonObject = RecipePosition.getJsonFromRecipe(recipePosition, debug, TAG);

    if (isActionEdit) {
      dlHelper.put(
          grocyApi.getObject(ENTITY.RECIPES_POS, recipePosition.getId()),
          jsonObject,
          response -> navigateUp(),
          error -> {
            showNetworkErrorMessage(error);
            if (debug) {
              Log.e(TAG, "saveEntry: " + error);
            }
          }
      );
    } else {
      dlHelper.post(
          grocyApi.getObjects(ENTITY.RECIPES_POS),
          jsonObject,
          response -> navigateUp(),
          error -> {
            showNetworkErrorMessage(error);
            if (debug) {
              Log.e(TAG, "saveEntry: " + error);
            }
          }
      );
    }
  }

  private void fillWithRecipeIfNecessary() {
    if (!isActionEdit || formData.isFilledWithRecipePosition()) {
      return;
    }

    RecipePosition entry = args.getRecipePosition();
    assert entry != null;

    QuantityUnit quantityUnit = quantityUnitHashMap.get(entry.getQuantityUnitId());
    int maxDecimalPlacesAmount = sharedPrefs.getInt(
        STOCK.DECIMAL_PLACES_AMOUNT,
        SETTINGS_DEFAULT.STOCK.DECIMAL_PLACES_AMOUNT
    );

    setProduct(entry.getProductId(), null, (product, unitFactors) -> {
      double amount = entry.getAmount();
      Double factor = unitFactors.get(quantityUnit);
      if (!entry.isOnlyCheckSingleUnitInStock() && factor != null) {
        amount *= factor;
      }
      formData.getAmountLive().setValue(NumUtil.trimAmount(amount, maxDecimalPlacesAmount));
    });
    formData.getOnlyCheckSingleUnitInStockLive().setValue(entry.isOnlyCheckSingleUnitInStock());
    formData.setQuantityUnit(quantityUnitHashMap.get(entry.getQuantityUnitId()));
    formData.getVariableAmountLive().setValue(entry.getVariableAmount());
    formData.getNotCheckStockFulfillmentLive().setValue(entry.isNotCheckStockFulfillment());
    formData.getIngredientGroupLive().setValue(entry.getIngredientGroup());
    formData.getNoteLive().setValue(entry.getNote());
    if (entry.getPriceFactor() == 0) {
      entry.setPriceFactor(1);
    }
    formData.getPriceFactorLive().setValue(NumUtil.trimAmount(entry.getPriceFactor(), maxDecimalPlacesAmount));

    formData.setFilledWithRecipePosition(true);
  }

  public void deleteEntry() {
    if (!isActionEdit()) {
      return;
    }
    RecipePosition recipePosition = args.getRecipePosition();
    assert recipePosition != null;
    dlHelper.delete(
        grocyApi.getObject(
            ENTITY.RECIPES_POS,
            recipePosition.getId()
        ),
        response -> navigateUp(),
        this::showNetworkErrorMessage
    );
  }

  public void showInputProductBottomSheet(@NonNull String input) {
    Bundle bundle = new Bundle();
    bundle.putString(ARGUMENT.PRODUCT_INPUT, input);
    showBottomSheet(new InputProductBottomSheet(), bundle);
  }

  private void showMessageAndContinueScanning(String msg) {
    formData.clearForm();
    showMessage(msg);
    sendEvent(Event.CONTINUE_SCANNING);
  }

  private void showMessageAndContinueScanning(@StringRes int msg) {
    showMessageAndContinueScanning(getString(msg));
  }

  public boolean isActionEdit() {
    return isActionEdit;
  }

  @NonNull
  public MutableLiveData<Boolean> getIsLoadingLive() {
    return isLoadingLive;
  }

  @NonNull
  public MutableLiveData<InfoFullscreen> getInfoFullscreenLive() {
    return infoFullscreenLive;
  }

  public boolean isFeatureEnabled(String pref) {
    if (pref == null) {
      return true;
    }
    return sharedPrefs.getBoolean(pref, true);
  }

  @Override
  protected void onCleared() {
    dlHelper.destroy();
    super.onCleared();
  }

  public String getAction() {
    return args.getAction();
  }

  public RecipePosition getRecipePosition() {
    return args.getRecipePosition();
  }

  public Product getProduct() {
    return Product.getProductFromId(products, getRecipePosition().getProductId());
  }

  public ArrayList<QuantityUnit> getQuantityUnits() {
    assert formData.getOnlyCheckSingleUnitInStockLive().getValue() != null;
    if (formData.getOnlyCheckSingleUnitInStockLive().getValue() || formData.getQuantityUnitsFactorsLive().getValue() == null) {
      return new ArrayList<>(quantityUnitHashMap.values());
    } else {
      return new ArrayList<>(formData.getQuantityUnitsFactorsLive().getValue().keySet());
    }
  }

  public void setStockQuantityUnit() {
    ProductDetails productDetails = formData.getProductDetailsLive().getValue();
    if (productDetails == null) return;
    formData.setQuantityUnit(productDetails.getQuantityUnitStock());
  }

  private interface ProductLoadedListener {
    void onProductLoaded(Product product, HashMap<QuantityUnit, Double> unitFactors);
  }

  public static class RecipeEditIngredientEditViewModelFactory implements ViewModelProvider.Factory {

    private final Application application;
    private final RecipeEditIngredientEditFragmentArgs args;

    public RecipeEditIngredientEditViewModelFactory(
        Application application,
        RecipeEditIngredientEditFragmentArgs args
    ) {
      this.application = application;
      this.args = args;
    }

    @NonNull
    @Override
    @SuppressWarnings("unchecked")
    public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
      return (T) new RecipeEditIngredientEditViewModel(application, args);
    }
  }
}
