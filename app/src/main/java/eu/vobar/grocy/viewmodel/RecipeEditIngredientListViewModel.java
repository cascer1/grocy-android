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
import androidx.annotation.NonNull;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.preference.PreferenceManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import eu.vobar.grocy.Constants;
import eu.vobar.grocy.api.GrocyApi;
import eu.vobar.grocy.form.FormDataRecipeEditIngredientList;
import eu.vobar.grocy.fragment.RecipeEditIngredientListFragmentArgs;
import eu.vobar.grocy.helper.DownloadHelper;
import eu.vobar.grocy.model.InfoFullscreen;
import eu.vobar.grocy.model.Product;
import eu.vobar.grocy.model.QuantityUnit;
import eu.vobar.grocy.model.QuantityUnitConversionResolved;
import eu.vobar.grocy.model.Recipe;
import eu.vobar.grocy.model.RecipePosition;
import eu.vobar.grocy.repository.RecipeEditRepository;
import eu.vobar.grocy.util.ArrayUtil;

public class RecipeEditIngredientListViewModel extends BaseViewModel {

  private static final String TAG = RecipeEditIngredientListViewModel.class.getSimpleName();

  private final DownloadHelper dlHelper;
  private final GrocyApi grocyApi;
  private final RecipeEditRepository repository;
  private final FormDataRecipeEditIngredientList formData;
  private final RecipeEditIngredientListFragmentArgs args;

  private final MutableLiveData<Boolean> isLoadingLive;
  private final MutableLiveData<InfoFullscreen> infoFullscreenLive;

  private ArrayList<RecipePosition> recipePositions;
  private List<Product> products;
  private HashMap<Integer, QuantityUnit> quantityUnitHashMap;
  private List<QuantityUnitConversionResolved> unitConversions;

  private final Recipe recipe;
  private final boolean isActionEdit;

  public RecipeEditIngredientListViewModel(
      @NonNull Application application,
      @NonNull RecipeEditIngredientListFragmentArgs startupArgs
  ) {
    super(application);

    isLoadingLive = new MutableLiveData<>(false);
    dlHelper = new DownloadHelper(application, TAG, isLoadingLive::setValue, getOfflineLive());
    grocyApi = new GrocyApi(application);
    repository = new RecipeEditRepository(application);
    SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(getApplication());
    formData = new FormDataRecipeEditIngredientList(application, prefs, getBeginnerModeEnabled());
    args = startupArgs;
    isActionEdit = startupArgs.getAction().equals(Constants.ACTION.EDIT);
    infoFullscreenLive = new MutableLiveData<>();
    recipe = args.getRecipe();
  }

  public FormDataRecipeEditIngredientList getFormData() {
    return formData;
  }

  public String getAction() {
    return args.getAction();
  }

  public boolean isActionEdit() {
    return isActionEdit;
  }

  public void loadFromDatabase(boolean downloadAfterLoading) {
    repository.loadFromDatabase(data -> {

      this.recipePositions = (ArrayList<RecipePosition>) RecipePosition
          .getRecipePositionsFromRecipeId(data.getRecipePositions(), recipe.getId());
      this.products = Product.getProductsForRecipePositions(data.getProducts(), recipePositions);
      this.quantityUnitHashMap = ArrayUtil.getQuantityUnitsHashMap(data.getQuantityUnits());
      this.unitConversions = data.getQuantityUnitConversionsResolved();

      formData.getRecipePositionsLive().setValue(recipePositions);
      formData.getProductsLive().setValue(products);
      if (downloadAfterLoading) {
        downloadData(false);
      }
    }, error -> onError(error, TAG));
  }

  public void downloadData(boolean forceUpdate) {
    dlHelper.updateData(
        updated -> {
          if (updated) loadFromDatabase(false);
        },
        error -> onError(error, TAG),
        forceUpdate,
        false,
        RecipePosition.class,
        Product.class,
        QuantityUnit.class,
        QuantityUnitConversionResolved.class
    );
  }

  @NonNull
  public MutableLiveData<Boolean> getIsLoadingLive() {
    return isLoadingLive;
  }

  @NonNull
  public MutableLiveData<InfoFullscreen> getInfoFullscreenLive() {
    return infoFullscreenLive;
  }

  public MutableLiveData<ArrayList<RecipePosition>> getRecipePositionsLive() {
    return formData.getRecipePositionsLive();
  }

  @Override
  protected void onCleared() {
    dlHelper.destroy();
    super.onCleared();
  }

  public Recipe getRecipe() {
    return recipe;
  }

  public ArrayList<RecipePosition> getRecipePositions() {
    return new ArrayList<>(recipePositions);
  }

  public ArrayList<Product> getProducts() {
    return new ArrayList<>(products);
  }

  public HashMap<Integer, QuantityUnit> getQuantityUnitHashMap() {
    return quantityUnitHashMap;
  }

  public List<QuantityUnitConversionResolved> getUnitConversions() {
    return unitConversions;
  }

  public void deleteRecipePosition(int recipePositionId) {
    dlHelper.delete(
            grocyApi.getObject(GrocyApi.ENTITY.RECIPES_POS, recipePositionId),
            response -> downloadData(false),
            this::showNetworkErrorMessage
    );
  }

  public static class RecipeEditIngredientListViewModelFactory implements
      ViewModelProvider.Factory {

    private final Application application;
    private final RecipeEditIngredientListFragmentArgs args;

    public RecipeEditIngredientListViewModelFactory(
        Application application,
        RecipeEditIngredientListFragmentArgs args
    ) {
      this.application = application;
      this.args = args;
    }

    @NonNull
    @Override
    @SuppressWarnings("unchecked")
    public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
      return (T) new RecipeEditIngredientListViewModel(application, args);
    }
  }
}
